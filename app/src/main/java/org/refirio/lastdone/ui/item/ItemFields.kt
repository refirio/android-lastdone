package org.refirio.lastdone.ui.item

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import org.refirio.lastdone.R
import org.refirio.lastdone.domain.rules.isValidItemIcon

internal enum class ItemFieldError { BlankName, InvalidIcon }

internal fun validateItemFields(name: String, icon: String): ItemFieldError? = when {
    name.isBlank() -> ItemFieldError.BlankName
    !isValidItemIcon(icon) -> ItemFieldError.InvalidIcon
    else -> null
}

@Composable
internal fun ItemFields(
    name: String,
    icon: String,
    memo: String,
    enabled: Boolean,
    error: ItemFieldError?,
    onNameChange: (String) -> Unit,
    onIconChange: (String) -> Unit,
    onMemoChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.item_name_required)) },
        isError = error == ItemFieldError.BlankName,
        supportingText = if (error == ItemFieldError.BlankName) {
            { Text(stringResource(R.string.item_name_error)) }
        } else null,
        singleLine = true,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = icon,
        onValueChange = onIconChange,
        label = { Text(stringResource(R.string.item_icon_optional)) },
        leadingIcon = if (icon.isBlank()) {
            { Icon(painterResource(R.drawable.ic_event), contentDescription = null) }
        } else null,
        isError = error == ItemFieldError.InvalidIcon,
        supportingText = if (error == ItemFieldError.InvalidIcon) {
            { Text(stringResource(R.string.item_icon_error)) }
        } else null,
        singleLine = true,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = memo,
        onValueChange = onMemoChange,
        label = { Text(stringResource(R.string.item_memo_optional)) },
        minLines = 3,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun FormError(message: Int) {
    Text(
        text = stringResource(message),
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

