//? if fancy_menu {
package dev.isxander.controlify.compatibility.fancymenu;

import de.keksuccino.fancymenu.customization.layout.editor.LayoutEditorScreen;

/**
 * Keeps layouts saved with the old action identifier working on FancyMenu versions that accept it.
 * Hidden from the editor so the action isn't listed twice.
 */
final class LegacyOpenControlifySettingsAction extends OpenControlifySettingsAction {
    LegacyOpenControlifySettingsAction() {
        super("controlify:open-settings");
    }

    @Override
    public boolean shouldShowUpInEditorActionMenu(LayoutEditorScreen screen) {
        return false;
    }
}
//?}
