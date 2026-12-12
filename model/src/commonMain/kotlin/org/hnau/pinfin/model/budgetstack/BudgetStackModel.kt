@file:UseSerializers(
    MutableStateFlowSerializer::class,
)

package org.hnau.pinfin.model.budgetstack

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.stack.NonEmptyStack
import org.hnau.commons.app.model.stack.SkeletonWithModel
import org.hnau.commons.app.model.stack.goBackHandler
import org.hnau.commons.app.model.stack.modelsOnly
import org.hnau.commons.app.model.stack.push
import org.hnau.commons.app.model.stack.tryDropLast
import org.hnau.commons.app.model.stack.withModels
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.serialization.MutableStateFlowSerializer
import org.hnau.pinfin.model.BudgetSettingsModel
import org.hnau.pinfin.model.BudgetSwitchModel
import org.hnau.pinfin.model.CategoriesModel
import org.hnau.pinfin.model.CreateBudgetModel
import org.hnau.pinfin.model.TransactionViewModel
import org.hnau.pinfin.model.TransactionsModel
import org.hnau.pinfin.model.accountstack.AccountStackModel
import org.hnau.pinfin.model.budget.BudgetModel
import org.hnau.pinfin.model.budget.analytics.tab.periods.TransactionsOpener
import org.hnau.pinfin.model.categorystack.CategoryStackModel
import org.hnau.pinfin.model.transaction.edit.TransactionEditModel
import org.hnau.pinfin.model.utils.budget.repository.BudgetRepository

class BudgetStackModel internal constructor(
    private val scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Serializable
    data class Skeleton(
        val stack: MutableStateFlow<NonEmptyStack<BudgetStackElementSkeleton>> =
            MutableStateFlow(NonEmptyStack(ElementSkeleton.budget())),
    )

    @Pipe
    internal interface Dependencies {

        fun account(): AccountStackModel.Dependencies

        fun category(): CategoryStackModel.Dependencies

        fun settings(): BudgetSettingsModel.Dependencies

        fun create(): CreateBudgetModel.Dependencies

        fun opener(): BudgetStackOpenerImpl.Dependencies

        fun switch(): BudgetSwitchModel.Dependencies

        @Pipe
        interface WithOpeners {

            fun budget(): BudgetModel.Dependencies

            fun transactionView(): TransactionViewModel.Dependencies

            fun transactionEdit(): TransactionEditModel.Dependencies

            fun transactions(): TransactionsModel.Dependencies

            fun categories(): CategoriesModel.Dependencies
        }

        fun withOpener(
            opener: BudgetStackOpener,
            transactionsOpener: TransactionsOpener,
        ): WithOpeners

        val budgetRepository: BudgetRepository
    }

    @SealUp(
        variants = [
            Variant(
                type = BudgetModel::class,
                identifier = "budget",
            ),
            Variant(
                type = TransactionViewModel::class,
                identifier = "transactionView",
            ),
            Variant(
                type = TransactionEditModel::class,
                identifier = "transactionEdit",
            ),
            Variant(
                type = TransactionsModel::class,
                identifier = "transactions",
            ),
            Variant(
                type = AccountStackModel::class,
                identifier = "account",
            ),
            Variant(
                type = CategoriesModel::class,
                identifier = "categories",
            ),
            Variant(
                type = CategoryStackModel::class,
                identifier = "category",
            ),
            Variant(
                type = BudgetSettingsModel::class,
                identifier = "settings",
            ),
            Variant(
                type = CreateBudgetModel::class,
                identifier = "create",
            ),
            Variant(
                type = BudgetSwitchModel::class,
                identifier = "switch",
            ),
        ],
        wrappedValuePropertyName = "model",
        sealedInterfaceName = "BudgetStackElementModel",
    )
    interface Element {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(
                type = BudgetModel.Skeleton::class,
                identifier = "budget",
            ),
            Variant(
                type = TransactionViewModel.Skeleton::class,
                identifier = "transactionView",
            ),
            Variant(
                type = TransactionEditModel.Skeleton::class,
                identifier = "transactionEdit",
            ),
            Variant(
                type = TransactionsModel.Skeleton::class,
                identifier = "transactions",
            ),
            Variant(
                type = AccountStackModel.Skeleton::class,
                identifier = "account",
            ),
            Variant(
                type = Unit::class,
                identifier = "categories",
            ),
            Variant(
                type = CategoryStackModel.Skeleton::class,
                identifier = "category",
            ),
            Variant(
                type = BudgetSettingsModel.Skeleton::class,
                identifier = "settings",
            ),
            Variant(
                type = CreateBudgetModel.Skeleton::class,
                identifier = "create",
            ),
            Variant(
                type = Unit::class,
                identifier = "switch",
            ),
        ],
        wrappedValuePropertyName = "skeleton",
        sealedInterfaceName = "BudgetStackElementSkeleton",
        serializable = true,
    )
    interface ElementSkeleton {

        companion object
    }

    private val dependenciesWithOpeners: Dependencies.WithOpeners = dependencies.withOpener(
        opener = BudgetStackOpenerImpl(
            stack = skeleton.stack,
            dependencies = dependencies.opener(),
        ),
        transactionsOpener = { filters ->
            skeleton.stack.push(
                ElementSkeleton.transactions(
                    transactions = TransactionsModel.Skeleton.create(
                        initialFilters = filters,
                    ),
                )
            )
        }
    )

    private val stackWithModels: StateFlow<NonEmptyStack<SkeletonWithModel<BudgetStackElementSkeleton, BudgetStackElementModel>>> =
        skeleton
            .stack
            .withModels(
                scope = scope,
                getKey = BudgetStackElementSkeleton::ordinal,
            ) { modelScope, skeleton ->
                createModel(
                    modelScope = modelScope,
                    skeleton = skeleton,
                )
            }

    private fun createModel(
        modelScope: CoroutineScope,
        skeleton: BudgetStackElementSkeleton,
    ): BudgetStackElementModel = skeleton.fold(
        ifBudget = { budgetSkeleton ->
            Element.budget(
                BudgetModel(
                    scope = modelScope,
                    skeleton = budgetSkeleton,
                    dependencies = dependenciesWithOpeners.budget(),
                ),
            )
        },
        ifTransactionEdit = { transactionEditSkeleton ->
            Element.transactionEdit(
                TransactionEditModel(
                    scope = modelScope,
                    skeleton = transactionEditSkeleton,
                    dependencies = dependenciesWithOpeners.transactionEdit(),
                    onReady = { this@BudgetStackModel.skeleton.stack.tryDropLast() },
                ),
            )
        },
        ifTransactionView = { transactionViewSkeleton ->
            Element.transactionView(
                TransactionViewModel(
                    scope = modelScope,
                    skeleton = transactionViewSkeleton,
                    dependencies = dependenciesWithOpeners.transactionView(),
                    onReady = { this@BudgetStackModel.skeleton.stack.tryDropLast() },
                ),
            )
        },
        ifTransactions = { transactionsSkeleton ->
            Element.transactions(
                TransactionsModel(
                    scope = modelScope,
                    skeleton = transactionsSkeleton,
                    dependencies = dependenciesWithOpeners.transactions(),
                ),
            )
        },
        ifAccount = { accountSkeleton ->
            Element.account(
                AccountStackModel(
                    scope = modelScope,
                    skeleton = accountSkeleton,
                    dependencies = dependencies.account(),
                    onReady = { this@BudgetStackModel.skeleton.stack.tryDropLast() },
                ),
            )
        },
        ifCategories = {
            Element.categories(
                CategoriesModel(
                    scope = modelScope,
                    dependencies = dependenciesWithOpeners.categories(),
                ),
            )
        },
        ifCategory = { categorySkeleton ->
            Element.category(
                CategoryStackModel(
                    scope = modelScope,
                    skeleton = categorySkeleton,
                    dependencies = dependencies.category(),
                    onReady = { this@BudgetStackModel.skeleton.stack.tryDropLast() },
                ),
            )
        },
        ifSettings = { settingsSkeleton ->
            Element.settings(
                BudgetSettingsModel(
                    scope = scope,
                    skeleton = settingsSkeleton,
                    dependencies = dependencies.settings(),
                    close = { this@BudgetStackModel.skeleton.stack.tryDropLast() },
                ),
            )
        },
        ifCreate = { createSkeleton ->
            Element.create(
                CreateBudgetModel(
                    scope = scope,
                    skeleton = createSkeleton,
                    dependencies = dependencies.create(),
                ),
            )
        },
        ifSwitch = {
            Element.switch(
                BudgetSwitchModel(
                    scope = scope,
                    dependencies = dependencies.switch(),
                ),
            )
        }
    )

    val stack: StateFlow<NonEmptyStack<BudgetStackElementModel>> =
        stackWithModels.modelsOnly(scope)

    val goBackHandler: GoBackHandler = stackWithModels.goBackHandler(
        scope = scope,
        extractGoBackHandler = BudgetStackElementModel::goBackHandler,
        updateSkeletonStack = skeleton.stack::value::set,
    )
}