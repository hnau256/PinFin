@file:UseSerializers(
    MutableStateFlowSerializer::class,
)

package org.hnau.pinfin.model.filter

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateRange
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.combineStateWith
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.coroutines.flow.state.stickNotNull
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.serialization.LocalDateRangeSerializer
import org.hnau.commons.kotlin.serialization.MutableStateFlowSerializer
import org.hnau.pinfin.model.filter.pageable.SelectAccountsModel
import org.hnau.pinfin.model.filter.pageable.SelectCategoriesModel

class FilterModel internal constructor(
    private val scope: CoroutineScope,
    dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe
    internal interface Dependencies {

        fun categories(): SelectCategoriesModel.Dependencies

        fun accounts(): SelectAccountsModel.Dependencies
    }

    @Fold
    enum class Tab {
        SelectedCategories,
        SelectedAccounts;

        companion object {

            val default: Tab
                get() = SelectedCategories
        }
    }

    @Serializable
    data class Skeleton(
        val categories: SelectCategoriesModel.Skeleton,
        val accounts: SelectAccountsModel.Skeleton,
        val period: MutableStateFlow<@Serializable(LocalDateRangeSerializer::class) LocalDateRange?>,
        val selectedTab: MutableStateFlow<Tab?> =
            null.toMutableStateFlowAsInitial(),
    ) {

        companion object {

            fun create(
                initialFilters: Filters = Filters.empty,
            ): Skeleton = Skeleton(
                categories = SelectCategoriesModel.Skeleton.create(
                    initialSelectedCategoriesIds = initialFilters.categories,
                ),
                accounts = SelectAccountsModel.Skeleton.create(
                    initialSelectedAccountsIds = initialFilters.accounts,
                ),
                period = initialFilters.period.toMutableStateFlowAsInitial(),
            )
        }
    }

    class Config(
        val type: StateFlow<Pair<Tab, FilterConfigType>>,
        val categories: SelectCategoriesModel,
        val accounts: SelectAccountsModel,
    ) {

        @SealUp(
            variants = [
                Variant(
                    type = SelectCategoriesModel.Page::class,
                    identifier = "categories",
                ),
                Variant(
                    type = SelectAccountsModel.Page::class,
                    identifier = "accounts",
                ),
            ],
            wrappedValuePropertyName = "model",
            sealedInterfaceName = "FilterConfigType",
        )
        interface Type {

            companion object
        }
    }

    private fun createIsFocused(
        tab: Tab,
    ): StateFlow<Boolean> = skeleton
        .selectedTab
        .mapState(scope) { it == tab }

    private fun createRequestFocus(
        tab: Tab,
    ): () -> Unit = {
        skeleton.selectedTab.value = tab
    }

    val categories = SelectCategoriesModel(
        scope = scope,
        dependencies = dependencies.categories(),
        skeleton = skeleton.categories,
        isFocused = createIsFocused(Tab.SelectedCategories),
        requestFocus = createRequestFocus(Tab.SelectedCategories),
    )

    val accounts = SelectAccountsModel(
        scope = scope,
        dependencies = dependencies.accounts(),
        skeleton = skeleton.accounts,
        isFocused = createIsFocused(Tab.SelectedAccounts),
        requestFocus = createRequestFocus(Tab.SelectedAccounts),
    )

    val period: MutableStateFlow<LocalDateRange?>
        get() = skeleton.period

    fun clearPeriod() {
        skeleton.period.value = null
    }

    val filters: StateFlow<Filters> = combineState(
        scope = scope,
        first = categories.selectedCategoriesIds,
        second = accounts.selectedAccountsIds,
    ) { categories, accounts ->
        categories to accounts
    }.combineStateWith(
        scope = scope,
        other = skeleton.period,
    ) { (categories, accounts), period ->
        Filters(
            accounts = accounts,
            categories = categories,
            period = period,
        )
    }

    val config: StateFlow<Config?> = skeleton
        .selectedTab
        .stickNotNull(scope)
        .mapState(scope) { selectedTabOrNull ->
            selectedTabOrNull?.let { selectedTab ->
                Config(
                    type = selectedTab.mapState(scope) { tab ->
                        val model = tab.fold(
                            ifSelectedCategories = {
                                Config.Type.categories(
                                    categories.createPage(),
                                )
                            },
                            ifSelectedAccounts = {
                                Config.Type.accounts(
                                    accounts.createPage(),
                                )
                            },
                        )
                        tab to model
                    },
                    categories = categories,
                    accounts = accounts,
                )
            }
        }

    fun switchConfigVisibility() {
        skeleton.selectedTab.update { selected ->
            selected.foldNullable(
                ifNull = { Tab.default },
                ifNotNull = { null }
            )
        }
    }

    val goBackHandler: GoBackHandler = skeleton
        .selectedTab
        .mapState(scope) { selectedTabOeNull ->
            selectedTabOeNull?.let {
                { skeleton.selectedTab.value = null }
            }
        }
}