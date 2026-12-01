package io.rudione.chatone.domain.platform.auth

import io.rudione.chatone.domain.model.AccountRef

fun interface AccessTokens {
    suspend fun forAccount(account: AccountRef): String?
}
