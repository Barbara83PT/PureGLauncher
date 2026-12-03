package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens

/**
 * Diálogo simples para configurar ou limpar o TMDB Read Access Token (opcional).
 */
@Composable
fun TmdbTokenDialog(
    initialToken: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var tokenText by remember(initialToken) { mutableStateOf(initialToken) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            colors = SurfaceDefaults.colors(
                containerColor = PureGTokens.SurfacePanel,
                contentColor = PureGTokens.OnSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, PureGTokens.BorderStrong, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_tmdb_token_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = PureGTokens.OnSurface,
                )
                Text(
                    text = stringResource(R.string.settings_tmdb_token_dialog_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureGTokens.OnSurfaceSecondary,
                )
                BasicTextField(
                    value = tokenText,
                    onValueChange = { tokenText = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = PureGTokens.OnSurface,
                        fontSize = 14.sp,
                    ),
                    cursorBrush = SolidColor(PureGColors.Primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureGColors.SurfaceContainer, RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, PureGTokens.BorderSubtle), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(onClick = onDismiss) {
                        Text(text = stringResource(android.R.string.cancel))
                    }
                    if (tokenText.isNotBlank()) {
                        Button(onClick = { onSave("") }) {
                            Text(text = stringResource(R.string.settings_tmdb_token_clear))
                        }
                    }
                    Button(onClick = { onSave(tokenText.trim()) }) {
                        Text(text = stringResource(android.R.string.ok))
                    }
                }
            }
        }
    }
}
