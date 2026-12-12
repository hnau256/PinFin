package org.hnau.pinfin.projector.budget.analytics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import arrow.core.toNonEmptyListOrThrow
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.STabs
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.uikit.TopBarDefaults
import org.hnau.commons.app.projector.uikit.utils.Dimens
import org.hnau.commons.app.projector.utils.Overcompose
import org.hnau.commons.app.projector.utils.plus
import org.hnau.commons.app.projector.utils.rememberPagerState
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.pinfin.model.budget.analytics.AnalyticsModel
import org.hnau.pinfin.model.budget.analytics.tab.AnalyticsTab
import org.hnau.pinfin.model.budget.analytics.tab.AnalyticsTabValues
import org.hnau.pinfin.projector.Localization
import org.hnau.pinfin.projector.budget.analytics.periods.PeriodsAnalyticsProjector

@OptIn(ExperimentalMaterial3Api::class)
internal class AnalyticsProjector(
    scope: CoroutineScope,
    private val model: AnalyticsModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        fun accounts(): AccountsProjector.Dependencies

        // Заменяет старый GraphProjector в этой вкладке (см. docs/analytics-v2-plan.md,
        // "2.6. Структура кода") - идентификатор варианта "graph" сохранён, т.к. привязан к
        // AnalyticsTab.Graph (персистится в Skeleton).
        fun graph(): PeriodsAnalyticsProjector.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = AccountsProjector::class,
                identifier = "accounts",
            ),
            Variant(
                type = PeriodsAnalyticsProjector::class,
                identifier = "graph",
            ),
        ],
        wrappedValuePropertyName = "projector",
        sealedInterfaceName = "AnalyticsTabProjector",
    )
    interface TabProjector {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val tabs: AnalyticsTabValues<AnalyticsTabProjector> = AnalyticsTabValues(
        accounts = TabProjector.accounts(
            AccountsProjector(
                model = model.accounts,
                dependencies = dependencies.accounts(),
            )
        ),
        graph = TabProjector.graph(
            PeriodsAnalyticsProjector(
                scope = scope,
                model = model.periods,
                dependencies = dependencies.graph(),
            ),
        )
    )

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        val selectedTab by model.selectedTab.collectAsState()
        Overcompose(
            contentPadding = contentPadding + PaddingValues(top = TopBarDefaults.separationTop),
            modifier = Modifier.fillMaxSize(),
            top = { contentPadding ->
                Box(
                    modifier = Modifier
                        .padding(contentPadding)
                        .padding(
                            bottom = Dimens.separation,
                        )
                        .height(TopBarDefaults.height),
                    contentAlignment = Alignment.Center,
                ) {
                    STabs(
                        items = remember { AnalyticsTab.entries.toList().toNonEmptyListOrThrow() },
                        getSelection = { selectedTab },
                        onSelectionChanged = { model.selectedTab.value = it },
                    ) { tab ->
                        SText(
                            text = tab.title(
                                localization = dependencies.localization,
                            ),
                        )
                    }
                }
            },
        ) { contentPadding ->
            HorizontalPager(
                state = rememberPagerState(model.selectedTab),
            ) { i ->
                val tab = AnalyticsTab.entries[i]
                tabs[tab].Content(
                    contentPadding = contentPadding,
                )
            }
        }
    }
}