@file:UseSerializers(
    MutableStateFlowSerializer::class,
)

package org.hnau.pinfin.model.filter.pageable

import arrow.core.NonEmptyList
import arrow.core.NonEmptySet
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.combineStateWith
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.mapMutableState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.ifNull
import org.hnau.commons.kotlin.ifTrue
import org.hnau.commons.kotlin.serialization.MutableStateFlowSerializer
import org.hnau.pinfin.data.AccountId
import org.hnau.pinfin.model.utils.budget.repository.BudgetRepository
import org.hnau.pinfin.model.utils.budget.state.AccountIdWithInfo
import org.hnau.pinfin.model.utils.budget.state.AccountInfo

class SelectAccountsModel internal constructor(
    scope: CoroutineScope,
    dependencies: Dependencies,
    private val skeleton: Skeleton,
    val isFocused: StateFlow<Boolean>,
    val requestFocus: () -> Unit,
) {

    @Pipe
    internal interface Dependencies {

        val budgetRepository: BudgetRepository
    }

    @Serializable
    data class Skeleton(
        val selectedAccounts: MutableStateFlow<Set<AccountId>>,
    ) {

        companion object {

            fun create(
                initialSelectedAccountsIds: NonEmptySet<AccountId>?,
            ): Skeleton = Skeleton(
                selectedAccounts = initialSelectedAccountsIds
                    .ifNull { emptyList() }
                    .toSet()
                    .toMutableStateFlowAsInitial(),
            )
        }
    }

    class Page(
        val accounts: StateFlow<List<Account>>,
    ) {

        data class Account(
            val id: AccountId,
            val info: AccountInfo,
            val selected: MutableStateFlow<Boolean>,
        )

        val goBackHandler: GoBackHandler
            get() = NeverGoBackHandler
    }

    private val accounts: StateFlow<List<Page.Account>> = dependencies
        .budgetRepository
        .state
        .mapWithScope(scope) { scope, state ->
            state
                .accounts
                .map { idWithAccount ->
                    val id = idWithAccount.key

                    val updateIds: (Set<AccountId>, Boolean) -> Set<AccountId> =
                        { selectedIds, selected ->
                            selected.foldBoolean(
                                ifTrue = { selectedIds + id },
                                ifFalse = { selectedIds - id }
                            )
                        }

                    Page.Account(
                        id = idWithAccount.key,
                        info = idWithAccount.value,
                        selected = skeleton
                            .selectedAccounts
                            .mapMutableState(
                                scope = scope,
                                transform = { selectedIds -> id in selectedIds },
                                set = { selected ->
                                    update { selectedIds ->
                                        updateIds(selectedIds, selected)
                                    }
                                },
                                compareAndSet = { expectSelected, selected ->
                                    val current = value
                                    compareAndSet(
                                        updateIds(current, expectSelected),
                                        updateIds(current, selected),
                                    )
                                },
                            )
                    )
                }
        }

    val selectedAccounts: StateFlow<NonEmptyList<AccountIdWithInfo>?> = accounts
        .mapWithScope(scope) { scope, accounts ->
            accounts.map { account ->
                account
                    .selected
                    .mapState(scope) { selected ->
                        selected.ifTrue {
                            KeyValue(
                                key = account.id,
                                value = account.info,
                            )
                        }
                    }
            }
        }
        .flatMapWithScope(
            scope = scope,
        ) { scope, accounts ->
            accounts
                .drop(1)
                .fold(
                    initial = accounts
                        .firstOrNull()
                        .foldNullable(
                            ifNull = { emptySet<AccountIdWithInfo>().toMutableStateFlowAsInitial() },
                            ifNotNull = { first ->
                                first.mapState(scope) { setOfNotNull(it) }
                            }
                        ),
                ) { acc, accountOrNull ->
                    acc
                        .combineStateWith(
                            scope = scope,
                            other = accountOrNull,
                        ) { acc, accountOrNull ->
                            accountOrNull.foldNullable(
                                ifNull = { acc },
                                ifNotNull = { acc + it }
                            )
                        }
                }
                .mapState(scope) { accounts ->
                    accounts
                        .toList()
                        .sortedBy(KeyValue<*, AccountInfo>::value)
                        .toNonEmptyListOrNull()
                }
        }

    val selectedAccountsIds: StateFlow<NonEmptySet<AccountId>?> = selectedAccounts
        .mapState(scope) { accounts ->
            accounts
                ?.map { idWithAccount -> idWithAccount.key }
                ?.toNonEmptySet()
        }

    fun clear() {
        skeleton.selectedAccounts.value = emptySet()
    }

    fun createPage(): Page = Page(
        accounts = accounts,
    )

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}