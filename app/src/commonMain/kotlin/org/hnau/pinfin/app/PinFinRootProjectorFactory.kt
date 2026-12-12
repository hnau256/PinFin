package org.hnau.pinfin.app

import org.hnau.commons.app.model.theme.color.Hue
import org.hnau.commons.app.projector.app.RootProjectorFactory
import org.hnau.pinfin.model.RootModel
import org.hnau.pinfin.projector.Localization
import org.hnau.pinfin.projector.RootProjector
import org.hnau.pinfin.projector.RootProjectorDependenciesInputs

val PinFinRootProjectorFactory: RootProjectorFactory<RootModel, RootProjector> = RootProjectorFactory(
    fallbackHue = Hue(300),
    createRootProjector = { scope, model, _ ->
        RootProjector(
            scope = scope,
            inputs = RootProjectorDependenciesInputs(
                localization = Localization.default,
            ),
            model = model,
        )
    },
    content = { rootProjector, contentPadding ->
        rootProjector.Content(
            contentPadding = contentPadding,
        )
    },
)
