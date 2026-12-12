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
import org.hnau.pinfin.data.CategoryId
import org.hnau.pinfin.model.utils.budget.repository.BudgetRepository
import org.hnau.pinfin.model.utils.budget.state.CategoryIdWithInfo
import org.hnau.pinfin.model.utils.budget.state.CategoryInfo

class SelectCategoriesModel internal constructor(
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
        val selectedCategories: MutableStateFlow<Set<CategoryId?>>,
    ) {

        companion object {

            fun create(
                initialSelectedCategoriesIds: NonEmptySet<CategoryId?>?,
            ): Skeleton = Skeleton(
                selectedCategories = initialSelectedCategoriesIds
                    .ifNull { emptyList() }
                    .toSet()
                    .toMutableStateFlowAsInitial(),
            )
        }
    }

    class Page(
        val categories: StateFlow<List<Category>>,
    ) {

        data class Category(
            val id: CategoryId,
            val info: CategoryInfo,
            val selected: MutableStateFlow<Boolean>,
        )

        val goBackHandler: GoBackHandler
            get() = NeverGoBackHandler
    }

    private val categories: StateFlow<List<Page.Category>> = dependencies
        .budgetRepository
        .state
        .mapWithScope(scope) { scope, state ->
            state
                .categories
                .map { info ->
                    val id = info.key

                    val updateIds: (Set<CategoryId?>, Boolean) -> Set<CategoryId?> =
                        { selectedIds, selected ->
                            selected.foldBoolean(
                                ifTrue = { selectedIds + id },
                                ifFalse = { selectedIds - id }
                            )
                        }

                    Page.Category(
                        id = info.key,
                        info = info.value,
                        selected = skeleton
                            .selectedCategories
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

    val selectedCategories: StateFlow<NonEmptyList<CategoryIdWithInfo>?> =
        categories
            .mapWithScope(scope) { scope, categories ->
                categories.map { category ->
                    category
                        .selected
                        .mapState(scope) { selected ->
                            selected.ifTrue {
                                KeyValue(
                                    key = category.id,
                                    value = category.info,
                                )
                            }
                        }
                }
            }
            .flatMapWithScope(
                scope = scope,
            ) { scope, categories ->
                categories
                    .drop(1)
                    .fold(
                        initial = categories
                            .firstOrNull()
                            .foldNullable(
                                ifNull = { emptyList<CategoryIdWithInfo>().toMutableStateFlowAsInitial() },
                                ifNotNull = { first ->
                                    first.mapState(scope) { setOfNotNull(it) }
                                }
                            ),
                    ) { acc, categoryOrNull ->
                        acc
                            .combineStateWith(
                                scope = scope,
                                other = categoryOrNull,
                            ) { acc, categoryOrNull ->
                                categoryOrNull.foldNullable(
                                    ifNull = { acc },
                                    ifNotNull = { acc + it }
                                )
                            }
                    }
                    .mapState(scope) { categories ->
                        categories
                            .toList()
                            .sortedBy { it.value }
                            .toNonEmptyListOrNull()
                    }
            }

    val selectedCategoriesIds: StateFlow<NonEmptySet<CategoryId?>?> = selectedCategories
        .mapState(scope) { categories ->
            categories
                ?.map { category -> category.key }
                ?.toNonEmptySet()
        }

    fun clear() {
        skeleton.selectedCategories.value = emptySet()
    }

    fun createPage(): Page = Page(
        categories = categories,
    )

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}