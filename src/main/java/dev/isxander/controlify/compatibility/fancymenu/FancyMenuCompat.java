//? if fancy_menu {
package dev.isxander.controlify.compatibility.fancymenu;

import de.keksuccino.fancymenu.customization.action.ActionRegistry;
import dev.isxander.controlify.utils.CUtil;

public final class FancyMenuCompat {
    public static void registerActions() {
        ActionRegistry.register(new OpenControlifySettingsAction());

        try {
            ActionRegistry.register(new LegacyOpenControlifySettingsAction());
        } catch (RuntimeException | LinkageError e) {
            // FancyMenu 3.7+ rejects ':' identifiers and logs the rejection itself; failures of the optional alias are non-fatal.
            CUtil.LOGGER.debugLog("Failed to register legacy FancyMenu action identifier", e);
        }
    }
}
//?}
