package org.hnau.pinfin.projector.budget

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.util.fastForEach
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.uikit.state.StateContent
import org.hnau.commons.app.projector.uikit.transition.getTransitionSpecForSlideByCompare
import org.hnau.commons.app.projector.utils.Icon
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.Overcompose
import org.hnau.commons.app.projector.utils.toWindowInsets
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.pinfin.model.budget.BudgetModel
import org.hnau.pinfin.model.budget.BudgetPageModel
import org.hnau.pinfin.model.budget.BudgetTab
import org.hnau.pinfin.model.budget.fold
import org.hnau.pinfin.model.budget.tab
import org.hnau.pinfin.projector.Localization
import org.hnau.pinfin.projector.budget.analytics.AnalyticsProjector
import org.hnau.pinfin.projector.budget.manage.BudgetManageProjector
import org.hnau.pinfin.projector.budget.transactions.TransactionsProjector


internal class BudgetProjector(
    scope: CoroutineScope,
    private val model: BudgetModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        fun transactions(): TransactionsProjector.Dependencies

        fun analytics(): AnalyticsProjector.Dependencies

        fun manage(): BudgetManageProjector.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = TransactionsProjector::class,
                identifier = "transactions",
            ),
            Variant(
                type = AnalyticsProjector::class,
                identifier = "analytics",
            ),
            Variant(
                type = BudgetManageProjector::class,
                identifier = "manage",
            ),
        ],
        wrappedValuePropertyName = "projector",
        sealedInterfaceName = "BudgetPageProjector",
    )
    interface PageProjector {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val tabsCache: MutableMap<BudgetPageModel, Pair<BudgetTab, BudgetPageProjector>> =
        mutableMapOf()

    private val projector: StateFlow<Pair<BudgetTab, BudgetPageProjector>> = model
        .currentModel
        .mapState(scope) { model ->
            tabsCache.getOrPut(
                key = model,
            ) {
                val projector = model.fold(
                    ifTransactions = { transactionsModel ->
                        PageProjector.transactions(
                            TransactionsProjector(
                                scope = scope,
                                model = transactionsModel,
                                dependencies = dependencies.transactions(),
                            ),
                        )
                    },
                    ifAnalytics = { analyticsModel ->
                        PageProjector.analytics(
                            AnalyticsProjector(
                                scope = scope,
                                model = analyticsModel,
                                dependencies = dependencies.analytics(),
                            ),
                        )
                    },
                    ifManage = { budgetModel ->
                        PageProjector.manage(
                            BudgetManageProjector(
                                scope = scope,
                                model = budgetModel,
                                dependencies = dependencies.manage(),
                            ),
                        )
                    }
                )
                model.tab to projector
            }
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        val tabWithProjector by projector.collectAsState()
        Overcompose(
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
            bottom = { contentPadding ->
                NavigationBar(
                    modifier = Modifier.fillMaxWidth(),
                    windowInsets = contentPadding.toWindowInsets(),
                ) {
                    val selectedTab = tabWithProjector.first
                    BudgetTab.entries.fastForEach { tab ->
                        NavigationBarItem(
                            modifier = Modifier.navigationBarsPadding(),
                            selected = tab == selectedTab,
                            icon = { Icon(tab.icon) },
                            label = { Text(tab.title) },
                            onClick = { model.selectTab(tab) },
                        )
                    }
                }
            }
        ) { contentPadding ->
            tabWithProjector.StateContent(
                modifier = Modifier.fillMaxSize(),
                contentKey = { (tab) -> tab },
                transitionSpec = getTransitionSpecForSlideByCompare(
                    orientation = Orientation.Horizontal,
                    extractComparable = { (tab) -> tab },
                ),
                label = "BudgetPage",
            ) { (_, projector) ->
                projector.Content(
                    contentPadding = contentPadding,
                )
            }
        }
    }

    private val BudgetTab.icon: ImageVector
        get() = fold(
            ifTransactions = { Icons.AutoMirrored.Filled.List },
            ifAnalytics = { Icons.Filled.QueryStats },
            ifManage = { Icons.Filled.Build },
        )

    private val BudgetTab.title: String
        @Composable
        get() = fold(
            ifTransactions = { dependencies.localization.transactions },
            ifAnalytics = { dependencies.localization.analytics },
            ifManage = { dependencies.localization.manage },
        )
}