package io.rudione.chatone.domain.stream

object VisibleQualityLimit {

    const val NONE = Int.MAX_VALUE
    private const val FULL_DETAIL_SHARE = 0.98f

    fun tallestUseful(trackCount: Int, visibleHeight: Int, heightOf: (Int) -> Int): Int {
        if (visibleHeight <= 0) return NONE
        val enough = visibleHeight * FULL_DETAIL_SHARE
        var tallest = NONE
        for (index in 0 until trackCount) {
            val height = heightOf(index)
            if (height >= enough && height < tallest) tallest = height
        }
        return tallest
    }
}
