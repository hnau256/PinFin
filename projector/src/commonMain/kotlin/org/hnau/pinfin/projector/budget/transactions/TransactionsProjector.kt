package org.hnau.pinfin.projector.budget.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.uikit.ErrorPanel
import org.hnau.commons.app.projector.uikit.state.LoadableContent
import org.hnau.commons.app.projector.uikit.state.NullableStateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.app.projector.uikit.utils.Dimens
import org.hnau.commons.app.projector.utils.Icon
import org.hnau.commons.app.projector.utils.Overcompose
import org.hnau.commons.app.projector.utils.plus
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.pinfin.model.TransactionsModel
import org.hnau.pinfin.projector.Localization
import org.hnau.pinfin.projector.filter.FilterProjector
import org.hnau.pinfin.projector.utils.formatter.AmountFormatter
import org.hnau.pinfin.projector.utils.formatter.datetime.DateTimeFormatter
import kotlin.uuid.ExperimentalUuidApi

internal class TransactionsProjector(
    scope: CoroutineScope,
    private val model: TransactionsModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val dateTimeFormatter: DateTimeFormatter

        val amountFormatter: AmountFormatter


        val localization: Localization

        fun filter(): FilterProjector.Dependencies
    }

    private val filter = FilterProjector(
        scope = scope,
        model = model.filter,
        dependencies = dependencies.filter(),
    )

    @Composable
    fun Content(
        contentPadding: PaddingValues,
        showAddButton: Boolean = true,
    ) {
        Overcompose(
            contentPadding = contentPadding,
            top = { contentPadding ->
                filter.ContentAsTopBar(contentPadding)
            },
            bottom = { contentPadding ->
                Box {
                    showAddButton.foldBoolean(
                        ifTrue = {
                            AddTransactionButton(
                                contentPadding = contentPadding
                            )
                        },
                        ifFalse = {
                            Box(
                                modifier = Modifier.padding(contentPadding),
                            )
                        }
                    )
                }
            },
        ) { contentPadding ->
            Transactions(
                contentPadding = contentPadding,
            )
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    @Composable
    private fun Transactions(
        contentPadding: PaddingValues,
    ) {
        model
            .transactions
            .collectAsState()
            .value
            .NullableStateContent(
                transitionSpec = TransitionSpec.crossfade(),
                nullContent = {
                    ErrorPanel(
                        title = {
                            Text(dependencies.localization.noTransactions)
                        },
                        button = {
                            Button(
                                onClick = model::onAddTransactionClick,
                            ) {
                                Text(dependencies.localization.addTransaction)
                            }
                        }
                    )
                },
            ) { loadableTransactions ->
                loadableTransactions
                    .LoadableContent(
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = TransitionSpec.crossfade(),
                    ) { delayedTransactions ->
                        val items = delayedTransactions.value
                        LazyColumn(
                            contentPadding = contentPadding + PaddingValues(vertical = Dimens.separation),
                            verticalArrangement = Arrangement.spacedBy(Dimens.separation),
                            state = remember(items) { LazyListState(0, 0) },
                        ) {
                            items(
                                items = items,
                                key = { it.key.id },
                            ) { idWithTransaction ->
                                val currency by model.currency.collectAsState()
                                idWithTransaction.value.Content(
                                    dependencies = dependencies,
                                    currency = currency,
                                    onClick = {
                                        model.onViewTransactionClick(
                                            idWithTransaction.key,
                                            idWithTransaction.value,
                                        )
                                    },
                                )
                            }
                        }
                    }
            }
    }

    @Composable
    private fun AddTransactionButton(
        contentPadding: PaddingValues,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(Dimens.largeSeparation),
            contentAlignment = Alignment.BottomEnd,
        ) {
            FloatingActionButton(
                onClick = model::onAddTransactionClick,
            ) {
                Icon(Icons.Filled.Add)
            }
        }
    }
}