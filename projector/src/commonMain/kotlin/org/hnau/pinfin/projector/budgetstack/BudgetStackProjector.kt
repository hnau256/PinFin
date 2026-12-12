package org.hnau.pinfin.projector.budgetstack

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.stack.Content
import org.hnau.commons.app.projector.stack.StackProjectorTail
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.pinfin.model.budgetstack.BudgetStackElementModel
import org.hnau.pinfin.model.budgetstack.BudgetStackModel
import org.hnau.pinfin.model.budgetstack.fold
import org.hnau.pinfin.projector.BudgetSettingsProjector
import org.hnau.pinfin.projector.BudgetSwitchProjector
import org.hnau.pinfin.projector.CategoriesProjector
import org.hnau.pinfin.projector.CreateBudgetProjector
import org.hnau.pinfin.projector.TransactionViewProjector
import org.hnau.pinfin.projector.accountstack.AccountStackProjector
import org.hnau.pinfin.projector.budget.BudgetProjector
import org.hnau.pinfin.projector.budget.transactions.TransactionsProjector
import org.hnau.pinfin.projector.categorystack.CategoryStackProjector
import org.hnau.pinfin.projector.transaction.edit.TransactionEditProjector

internal class BudgetStackProjector(
    private val scope: CoroutineScope,
    private val model: BudgetStackModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun budget(): BudgetProjector.Dependencies

        fun transactionView(): TransactionViewProjector.Dependencies

        fun transactionEdit(): TransactionEditProjector.Dependencies

        fun transactions(): TransactionsProjector.Dependencies

        fun account(): AccountStackProjector.Dependencies

        fun categories(): CategoriesProjector.Dependencies

        fun category(): CategoryStackProjector.Dependencies

        fun settings(): BudgetSettingsProjector.Dependencies

        fun create(): CreateBudgetProjector.Dependencies

        fun switch(): BudgetSwitchProjector.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = BudgetProjector::class,
                identifier = "budget",
            ),
            Variant(
                type = TransactionViewProjector::class,
                identifier = "transactionView",
            ),
            Variant(
                type = TransactionEditProjector::class,
                identifier = "transactionEdit",
            ),
            Variant(
                type = TransactionsProjector::class,
                identifier = "transactions",
            ),
            Variant(
                type = AccountStackProjector::class,
                identifier = "account",
            ),
            Variant(
                type = CategoriesProjector::class,
                identifier = "categories",
            ),
            Variant(
                type = CategoryStackProjector::class,
                identifier = "category",
            ),
            Variant(
                type = BudgetSettingsProjector::class,
                identifier = "settings",
            ),
            Variant(
                type = CreateBudgetProjector::class,
                identifier = "create",
            ),
            Variant(
                type = BudgetSwitchProjector::class,
                identifier = "switch",
            ),
        ],
        wrappedValuePropertyName = "projector",
        sealedInterfaceName = "BudgetStackElementProjector",
    )
    interface Element {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val tail: StateFlow<StackProjectorTail<Int, BudgetStackElementProjector>> =
        StackProjectorTail(
            scope = scope,
            modelsStack = model.stack,
            extractKey = BudgetStackElementModel::ordinal,
            createProjector = { scope, model ->
                model.fold(
                    ifBudget = { budgetModel ->
                        Element.budget(
                            BudgetProjector(
                                scope = scope,
                                model = budgetModel,
                                dependencies = dependencies.budget(),
                            ),
                        )
                    },
                    ifTransactionView = { transactionModel ->
                        Element.transactionView(
                            TransactionViewProjector(
                                scope = scope,
                                model = transactionModel,
                                dependencies = dependencies.transactionView(),
                            ),
                        )
                    },
                    ifTransactionEdit = { transactionModel ->
                        Element.transactionEdit(
                            TransactionEditProjector(
                                scope = scope,
                                model = transactionModel,
                                dependencies = dependencies.transactionEdit(),
                            ),
                        )
                    },
                    ifTransactions = { transactionsModel ->
                        Element.transactions(
                            TransactionsProjector(
                                scope = scope,
                                model = transactionsModel,
                                dependencies = dependencies.transactions(),
                            ),
                        )
                    },
                    ifAccount = { accountModel ->
                        Element.account(
                            AccountStackProjector(
                                scope = scope,
                                model = accountModel,
                                dependencies = dependencies.account(),
                            ),
                        )
                    },
                    ifCategories = { categoriesModel ->
                        Element.categories(
                            CategoriesProjector(
                                model = categoriesModel,
                                dependencies = dependencies.categories(),
                            ),
                        )
                    },
                    ifCategory = { categoryModel ->
                        Element.category(
                            CategoryStackProjector(
                                scope = scope,
                                model = categoryModel,
                                dependencies = dependencies.category(),
                            ),
                        )
                    },
                    ifSettings = { settingsModel ->
                        Element.settings(
                            BudgetSettingsProjector(
                                scope = scope,
                                model = settingsModel,
                                dependencies = dependencies.settings(),
                            ),
                        )
                    },
                    ifCreate = { createModel ->
                        Element.create(
                            CreateBudgetProjector(
                                scope = scope,
                                model = createModel,
                                dependencies = dependencies.create(),
                            ),
                        )
                    },
                    ifSwitch = { switchModel ->
                        Element.switch(
                            BudgetSwitchProjector(
                                model = switchModel,
                                dependencies = dependencies.switch(),
                            ),
                        )
                    }
                )
            }
        )

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        tail.Content { elementProjector ->
            elementProjector.Content(
                contentPadding = contentPadding,
            )
        }
    }
}
