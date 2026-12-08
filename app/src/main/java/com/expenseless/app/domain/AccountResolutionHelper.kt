package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity

/**
 * Dynamic account and card resolution helpers that avoid hardcoded institution IDs.
 */
object AccountResolutionHelper {

    fun resolveDefaultCheckingAccountId(accounts: List<AccountEntity>): String? {
        val active = accounts.filter { !it.isArchived }
        return active.firstOrNull { it.type == "CHECKING" }?.id
            ?: active.firstOrNull()?.id
            ?: accounts.firstOrNull { it.type == "CHECKING" }?.id
            ?: accounts.firstOrNull()?.id
    }

    fun resolveDefaultSavingsAccountId(accounts: List<AccountEntity>): String? {
        val active = accounts.filter { !it.isArchived }
        return active.firstOrNull { it.type == "SAVINGS" }?.id
            ?: accounts.firstOrNull { it.type == "SAVINGS" }?.id
    }

    fun resolveDefaultVoucherAccountId(accounts: List<AccountEntity>): String? {
        val active = accounts.filter { !it.isArchived }
        return active.firstOrNull { it.type == "VOUCHER" }?.id
            ?: accounts.firstOrNull { it.type == "VOUCHER" }?.id
    }

    fun resolveDefaultCardId(cards: List<CardEntity>): String? {
        return cards.firstOrNull()?.id
    }
}
