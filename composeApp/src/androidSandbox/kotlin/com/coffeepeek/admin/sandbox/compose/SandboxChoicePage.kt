package com.coffeepeek.admin.sandbox.compose

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.coffeepeek.R
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsDivider
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsSection
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme

/** One setting: what it is about and where to look, then the choices with what each one does. */
@Composable
internal fun SandboxChoicePage(setting: SandboxSetting, onBack: () -> Unit) {
    val context = LocalContext.current
    SandboxPanelPage(setting.title, setting.about, R.string.sandbox_panel_back, onBack) {
        CoffeePeekSettingsSection(stringResource(R.string.sandbox_panel_choices)) {
            Column(Modifier.selectableGroup()) {
                setting.choices.forEachIndexed { index, choice ->
                    if (index > 0) CoffeePeekSettingsDivider()
                    SandboxChoiceRow(choice.text, index == setting.selected) {
                        if (setting.reopens) context.confirm(choice)
                        choice.select()
                    }
                }
            }
        }
    }
}

/** The panel closes after such a choice, so the message says what is on now. */
private fun Context.confirm(choice: SandboxChoice) =
    Toast.makeText(applicationContext, getString(R.string.sandbox_panel_confirmed, getString(choice.text.title)), Toast.LENGTH_LONG).show()

@Composable
private fun SandboxChoiceRow(text: SandboxText, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 56.dp)
        .padding(horizontal = CoffeePeekDimens.settingsRowPaddingH, vertical = CoffeePeekDimens.settingsRowPaddingV),
    Arrangement.spacedBy(CoffeePeekDimens.spacing3), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Text(stringResource(text.title), style = MaterialTheme.typography.bodyLarge)
        text.effect?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
    }
    if (selected) CoffeePeekIcon(CoffeePeekIcons.Check, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
}

@PreviewLightDark @Composable private fun SandboxChoicePagePreview() = CoffeePeekTheme {
    SandboxChoicePage(SandboxPanelState().groups(null)[1].settings.first()) {}
}
