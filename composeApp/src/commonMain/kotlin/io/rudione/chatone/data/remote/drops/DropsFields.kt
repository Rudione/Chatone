package io.rudione.chatone.data.remote.drops

internal object DropsFields {
    const val DROP =
        "id name requiredMinutesWatched requiredSubs startAt endAt preconditionDrops { id } " +
            "benefitEdges { benefit { id name imageAssetURL distributionType } }"
    const val SELF = "self { currentMinutesWatched currentSubs isClaimed dropInstanceID hasPreconditionsMet }"
    const val CAMPAIGN =
        "id name startAt endAt detailsURL imageURL accountLinkURL game { id displayName boxArtURL }"
    const val CATALOG_CAMPAIGN = "$CAMPAIGN status"
}
