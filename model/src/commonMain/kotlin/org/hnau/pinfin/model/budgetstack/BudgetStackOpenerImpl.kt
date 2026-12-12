package org.hnau.pinfin.model.budgetstack

import kotlinx.coroutines.flow.MutableStateFlow
import org.hnau.commons.app.model.stack.NonEmptyStack
import org.hnau.commons.app.model.stack.push
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.pinfin.data.AccountId
import org.hnau.pinfin.data.CategoryId
import org.hnau.pinfin.data.Transaction
import org.hnau.pinfin.data.TransactionType
import org.hnau.pinfin.data.records.FilteredRecord
import org.hnau.pinfin.model.BudgetSettingsModel
import org.hnau.pinfin.model.TransactionViewModel
import org.hnau.pinfin.model.transaction.edit.TransactionEditModel
import org.hnau.pinfin.model.utils.budget.repository.BudgetRepository
import org.hnau.pinfin.model.utils.budget.state.AccountIdWithInfo
import org.hnau.pinfin.model.utils.budget.state.AccountInfo
import org.hnau.pinfin.model.utils.budget.state.CategoryIdWithInfo
import org.hnau.pinfin.model.utils.budget.state.CategoryInfo

class BudgetStackOpenerImpl internal constructor(
    private val stack: MutableStateFlow<NonEmptyStack<BudgetStackElementSkeleton>>,
    private val dependencies: Dependencies,
) : BudgetStackOpener {

    @Pipe
    internal interface Dependencies {

        val budgetRepository: BudgetRepository
    }

    private fun open(
        skeleton: BudgetStackElementSkeleton,
    ) {
        stack.push(skeleton)
    }

    override fun openNewTransaction(
        transactionType: TransactionType,
    ) {
        open(
            BudgetStackModel.ElementSkeleton.transactionEdit(
                transactionEdit = TransactionEditModel.Skeleton.createForNew(
                    type = transactionType,
                )
            )
        )
    }

    override fun openViewTransaction(
        id: Transaction.Id,
        info: Transaction<AccountIdWithInfo, CategoryIdWithInfo, FilteredRecord<CategoryIdWithInfo>>
    ) {
        open(
            BudgetStackModel.ElementSkeleton.transactionView(
                transactionView = TransactionViewModel.Skeleton(
                    id = id,
                    transaction = info,
                )
            )
        )
    }

    override fun openEditTransaction(
        id: Transaction.Id,
        info: Transaction<AccountIdWithInfo, CategoryIdWithInfo, *>,
    ) {
        open(
            BudgetStackModel.ElementSkeleton.transactionEdit(
                transactionEdit = TransactionEditModel.Skeleton.create(
                    id = id,
                    transaction = info,
                )
            )
        )
    }

    override fun openConfigAccount(
        id: AccountId,
        info: AccountInfo,
    ) {
        open(
            BudgetStackModel.ElementSkeleton.account(
                id = id,
                info = info,
            )
        )
    }

    override fun openSettings() {
        open(
            BudgetStackModel.ElementSkeleton.settings(
                BudgetSettingsModel.Skeleton.create(
                    info = dependencies
                        .budgetRepository
                        .state
                        .value
                        .info,
                )
            )
        )
    }

    override fun openCreateBudget() {
        open(
            BudgetStackModel.ElementSkeleton.create()
        )
    }

    override fun openSwitchBudget() {
        open(
            BudgetStackModel.ElementSkeleton.switch
        )
    }

    override fun openCategories() {
        open(
            BudgetStackModel.ElementSkeleton.categories
        )
    }

    override fun openCategory(
        id: CategoryId,
        info: CategoryInfo,
    ) {
        open(
            BudgetStackModel.ElementSkeleton.category(
                id = id,
                info = info,
            )
        )
    }
}