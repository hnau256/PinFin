@file:UseSerializers(
    MutableStateFlowSerializer::class,
)

package org.hnau.pinfin.model.accountstack

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.commons.app.model.EditingString
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.toEditingString
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrCancelIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.combineStateWith
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.serialization.MutableStateFlowSerializer
import org.hnau.pinfin.data.AccountConfig
import org.hnau.pinfin.data.AccountId
import org.hnau.pinfin.data.Hue
import org.hnau.pinfin.model.utils.budget.repository.BudgetRepository
import org.hnau.pinfin.model.utils.budget.state.AccountInfo
import org.hnau.pinfin.model.utils.icons.IconVariant
import org.hnau.pinfin.model.utils.icons.icon

class AccountModel internal constructor(
    scope: CoroutineScope,
    private val id: AccountId,
    private val info: AccountInfo,
    val icon: StateFlow<IconVariant?>,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
    onReady: () -> Unit,
    val chooseIcon: () -> Unit,
) {

    @Pipe
    internal interface Dependencies {

        val budgetRepository: BudgetRepository
    }

    @Serializable
    data class Skeleton(
        val title: MutableStateFlow<EditingString>,
        val hue: MutableStateFlow<Hue>,
        val hideIfAmountIsZero: MutableStateFlow<Boolean>,
    ) {

        constructor(
            info: AccountInfo,
        ) : this(
            title = info.title.toEditingString().toMutableStateFlowAsInitial(),
            hue = info.hue.toMutableStateFlowAsInitial(),
            hideIfAmountIsZero = info.hideIfAmountIsZero.toMutableStateFlowAsInitial(),
        )
    }

    val title: MutableStateFlow<EditingString>
        get() = skeleton.title

    val hue: MutableStateFlow<Hue>
        get() = skeleton.hue

    private val nonEmptyTitle: StateFlow<String?> = title.mapState(scope) { title ->
        title
            .text
            .trim()
            .takeIf(String::isNotEmpty)
    }

    val titleIsCorrect: StateFlow<Boolean> =
        nonEmptyTitle.mapState(scope) { it != null }

    val hideIfAmountIsZero: MutableStateFlow<Boolean>
        get() = skeleton.hideIfAmountIsZero
    private val config: StateFlow<AccountConfig?> = nonEmptyTitle
        .combineStateWith(
            scope = scope,
            other = hue,
        ) { titleOrNull, hue ->
            titleOrNull?.let { title ->
                title to hue
            }
        }
        .combineStateWith(
            scope = scope,
            other = hideIfAmountIsZero,
        ) { titleWithHueOrNull, hideIfAmountIsZero ->
            titleWithHueOrNull?.let { (title, hue) ->
                Triple(title, hue, hideIfAmountIsZero)
            }
        }
        .combineStateWith(
            scope = scope,
            other = icon,
        ) { titleWithHueAndHideIfAmountIsZeroOrNull, icon ->
            titleWithHueAndHideIfAmountIsZeroOrNull?.let { (title, hue, hideIfAmountIfZero) ->
                AccountConfig(
                    title = title.takeIf { it != info.title },
                    hue = hue.takeIf { it != info.hue },
                    icon = icon.takeIf { it != info.icon }?.icon,
                    hideIfAmountIsZero = hideIfAmountIfZero.takeIf { it != info.hideIfAmountIsZero },
                )
            }
        }

    val save: StateFlow<StateFlow<ActionOrElse<Unit, CancelOrInProgress.Cancel>>?> = config
        .mapWithScope(scope) { scope, configOrNull ->
            configOrNull?.let { config ->
                actionOrCancelIfExecuting(scope) {
                    dependencies
                        .budgetRepository
                        .accounts
                        .addConfig(
                            id = id,
                            config = config,
                        )
                    onReady()
                }
            }
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler //TODO show cancel edit dialog
}