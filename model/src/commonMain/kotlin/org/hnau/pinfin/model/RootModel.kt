package org.hnau.pinfin.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor

class RootModel(
    scope: CoroutineScope,
    inputs: RootModelDependenciesInputs,
    skeleton: Skeleton,
) {

    private val dependencies: Dependencies = inputs.toRootModelDependencies()

    @Pipe(fromInputs = true)
    internal interface Dependencies {

        fun loadBudgets(): LoadBudgetsModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        var loadBudgets: LoadBudgetsModel.Skeleton? = null,
    )

    val loadBudgets = LoadBudgetsModel(
        scope = scope,
        dependencies = dependencies.loadBudgets(),
        skeleton = skeleton::loadBudgets
            .toAccessor()
            .getOrInit { LoadBudgetsModel.Skeleton() },
    )

    val goBackHandler: GoBackHandler
        get() = loadBudgets.goBackHandler
}