package com.geist.commandcenter.data

import java.util.Locale

/**
 * v6.1.1 Strict Calendar & Council Purview Guardrail:
 * Keeps ONLY items that mention "Hawk Mountain", mention "Frontier", or were added by Chad himself.
 * Out-of-purview items (other Scouting districts like Cacoosing, Appalachian, Blue Mountain, Schuylkill,
 * subscribed read-only third-party calendars, or external invites not mentioning Hawk Mountain / Frontier)
 * are dropped completely instead of being dimmed or collapsed.
 */
object CalendarPurviewFilter {
    const val USER_ADDED_COUNCIL_PREFIX = "user-ce-"

    private val EXPLICIT_OUTSIDE_DISTRICT_NAMES = setOf(
        "cacoosing",
        "appalachian",
        "blue mountain",
        "schuylkill",
        "battlefield",
        "conestoga",
        "susquehanna",
        "minsi trails",
        "cradle of liberty",
        "chester county",
        "pennsylvania dutch",
        "pa dutch",
        "new birth of freedom",
        "anthracite",
    )

    private val OUTSIDE_SCOUTING_TITLE_REGEX = Regex(
        """(?i)(?:\b(?:cacoosing)\b|^\s*\[(?:cacoosing|appalachian|blue\s+mountain|schuylkill|battlefield|conestoga|susquehanna|minsi\s+trails|cradle\s+of\s+liberty|anthracite)\]|(?:\b(?:appalachian|blue\s+mountain|schuylkill|battlefield|conestoga|susquehanna|minsi\s+trails|cradle\s+of\s+liberty|chester\s+county|pennsylvania\s+dutch|pa\s+dutch|new\s+birth\s+of\s+freedom|anthracite)\s+(?:district|council|roundtable|camporee|klondike|committee|commissioner|pinewood|court\s+of\s+honor|dinner|day\s+camp|cub\s+day\s+camp)))"""
    )

    private val EXTERNAL_SCOUTING_FEED_SIGNATURES = listOf(
        "247scouting.com",
        "scoutingevent.com",
        "hmc-bsa.org",
        "hawkmountainbsa",
        "blackpug",
        "tockify.com",
    )

    private val SUBSCRIBED_SYSTEM_OR_URL_CALENDAR_TOKENS = listOf(
        "#holiday@group.v.calendar.google.com",
        "#contacts@group.v.calendar.google.com",
        "#sports@group.v.calendar.google.com",
        "@import.calendar.google.com",
    )

    fun isExplicitOutsideScoutingDistrict(
        title: String,
        district: String = "",
        location: String = "",
    ): Boolean {
        val titleLower = title.lowercase(Locale.US)
        val distLower = district.trim().lowercase(Locale.US)
        if (titleLower.contains("frontier") || distLower.contains("frontier")) {
            return false
        }
        if (distLower.isNotBlank() && distLower in EXPLICIT_OUTSIDE_DISTRICT_NAMES) {
            return true
        }
        return OUTSIDE_SCOUTING_TITLE_REGEX.containsMatchIn(title)
    }

    fun mentionsHawkMountainOrFrontier(
        title: String,
        location: String = "",
        description: String = "",
        district: String = "",
        roleTag: String = "",
    ): Boolean {
        if (isExplicitOutsideScoutingDistrict(title = title, district = district, location = location)) {
            return false
        }
        val combined = "$title $district $roleTag $location $description".lowercase(Locale.US)
        return combined.contains("hawk mountain") || combined.contains("frontier")
    }

    fun isExternalScoutingFeedText(description: String = "", uidOrId: String = ""): Boolean {
        val hay = "$description $uidOrId".lowercase(Locale.US)
        return EXTERNAL_SCOUTING_FEED_SIGNATURES.any { hay.contains(it) }
    }

    /**
     * Determines whether a Google Calendar event was added by Chad himself (either via Geist Command Center
     * or created directly by Chad on one of his owned Google Calendars), versus coming from a subscribed/shared
     * external calendar feed or third-party organizer.
     */
    fun computeIsAddedByUserForGoogleEvent(
        accountEmail: String,
        ownerAccount: String = "",
        isOwnedCalendar: Boolean = false,
        organizerEmail: String = "",
        creatorEmail: String = "",
        isOrganizerSelf: Boolean = false,
        description: String = "",
        geistSyncKey: String = "",
        knownUserEmails: Set<String> = emptySet(),
        uidOrSyncId: String = "",
    ): Boolean {
        if (geistSyncKey.isNotBlank() || description.contains("Synced from Geist Command Center", ignoreCase = true)) {
            return true
        }
        if (isExternalScoutingFeedText(description = description, uidOrId = uidOrSyncId)) {
            return false
        }
        val ownerLower = ownerAccount.trim().lowercase(Locale.US)
        if (SUBSCRIBED_SYSTEM_OR_URL_CALENDAR_TOKENS.any { ownerLower.contains(it) }) {
            return false
        }

        val userEmails = buildSet {
            add("geisty3@gmail.com")
            if (accountEmail.isNotBlank()) add(accountEmail.trim().lowercase(Locale.US))
            knownUserEmails.forEach { if (it.isNotBlank()) add(it.trim().lowercase(Locale.US)) }
        }

        val creatorLower = creatorEmail.trim().lowercase(Locale.US)
        val orgLower = organizerEmail.trim().lowercase(Locale.US)

        if (isOrganizerSelf) return true
        if (creatorLower.isNotBlank() && creatorLower in userEmails) return true
        if (orgLower.isNotBlank() && orgLower in userEmails) return true

        if (isOwnedCalendar) {
            // Secondary calendars owned by Chad use their `<id>@group.calendar.google.com` as `ownerAccount` and `organizer`
            if (orgLower.isBlank() || (ownerLower.isNotBlank() && orgLower == ownerLower)) {
                return true
            }
        }
        return false
    }

    /**
     * Master purview check for synced Google Calendar events:
     * Keeps ONLY items that say "Hawk Mountain", say "Frontier", or were added by Chad.
     */
    fun isGoogleCalendarEventInPurview(
        title: String,
        location: String = "",
        description: String = "",
        isAddedByUser: Boolean,
        geistSyncKey: String = "",
    ): Boolean {
        if (geistSyncKey.isNotBlank()) return true
        if (isExplicitOutsideScoutingDistrict(title = title, location = location)) {
            return false
        }
        if (isAddedByUser) return true
        return mentionsHawkMountainOrFrontier(
            title = title,
            location = location,
            description = description,
        )
    }

    fun isUserAddedCouncilEvent(event: CouncilEventEntity): Boolean {
        if (event.id.startsWith(USER_ADDED_COUNCIL_PREFIX)) return true
        if (event.id.startsWith("ce-") || event.id.startsWith("auto-")) return false
        val notesLower = event.notes.lowercase(Locale.US)
        if (notesLower.contains("auto-imported") ||
            notesLower.contains("auto-detected") ||
            notesLower.contains("auto-scheduled") ||
            event.notes == "Monthly Frontier District Roundtable."
        ) {
            return false
        }
        return !isExplicitOutsideScoutingDistrict(
            title = event.title,
            district = event.district,
            location = event.location,
        )
    }

    fun isCouncilEventInPurview(event: CouncilEventEntity): Boolean {
        if (event.id.startsWith(USER_ADDED_COUNCIL_PREFIX)) return true
        if (isExplicitOutsideScoutingDistrict(title = event.title, district = event.district, location = event.location)) {
            return false
        }
        return isUserAddedCouncilEvent(event) ||
            mentionsHawkMountainOrFrontier(
                title = event.title,
                location = event.location,
                description = event.notes,
                district = event.district,
                roleTag = event.roleTag,
            )
    }
}
