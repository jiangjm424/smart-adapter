package jm.droid.lib.smartadapter.compose

interface SmartComposeRendererRegistry {
    fun <T : Any> registerRenderer(
        modelClass: Class<T>,
        renderer: ComposeItemRenderer<T>,
    )
}

interface SmartComposeRendererRegistrar {
    fun register(registry: SmartComposeRendererRegistry)
}
