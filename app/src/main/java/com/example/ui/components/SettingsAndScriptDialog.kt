package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.EndpointPreferences
import com.example.data.remote.AppsScriptTemplate
import com.example.model.Branch
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SettingsAndScriptDialog(
    currentUrls: Map<Branch, String>,
    onSaveUrls: (Map<Branch, String>) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val draftUrls = remember(currentUrls) {
        mutableStateMapOf<Branch, String>().apply {
            Branch.entries.forEach { branch ->
                put(branch, currentUrls[branch] ?: branch.defaultEndpointUrl)
            }
        }
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var copiedBanner by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        visible = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = AppMotion.DialogEnter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("settings_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close settings"
                            )
                        }
                    }

                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text(stringResource(R.string.settings_urls_tab)) },
                            icon = { Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("settings_tab_urls")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text(stringResource(R.string.settings_script_tab)) },
                            icon = { Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("settings_tab_script")
                        )
                    }

                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val direction = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 4 * direction } +
                                fadeIn(tween(220)))
                                .togetherWith(
                                    slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 4 * direction } +
                                        fadeOut(tween(160))
                                )
                        },
                        label = "settings_tab_content"
                    ) { tabIndex ->
                        if (tabIndex == 0) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 460.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_urls_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Branch.entries.forEach { branch ->
                                        val value = draftUrls[branch] ?: branch.defaultEndpointUrl
                                        val isInvalid = value.isNotBlank() && !EndpointPreferences.isValidEndpointUrl(value)
                                        OutlinedTextField(
                                            value = value,
                                            onValueChange = {
                                                draftUrls[branch] = it
                                                validationError = null
                                            },
                                            label = { Text("${branch.displayName} Web App URL") },
                                            isError = isInvalid,
                                            supportingText = if (isInvalid) {
                                                { Text("URL must start with https://") }
                                            } else {
                                                null
                                            },
                                            maxLines = 2,
                                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("endpoint_url_input_${branch.name.lowercase()}")
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = validationError != null,
                                        enter = AppMotion.SmoothExpandEnter,
                                        exit = AppMotion.SmoothShrinkExit
                                    ) {
                                        Text(
                                            text = validationError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            Branch.entries.forEach { branch ->
                                                draftUrls[branch] = branch.defaultEndpointUrl
                                            }
                                            onResetDefaults()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_reset_defaults_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RestartAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.settings_reset_defaults))
                                    }

                                    Button(
                                        onClick = {
                                            val invalidBranch = Branch.entries.firstOrNull { branch ->
                                                val url = draftUrls[branch].orEmpty().trim()
                                                url.isNotEmpty() && !EndpointPreferences.isValidEndpointUrl(url)
                                            }
                                            if (invalidBranch != null) {
                                                validationError = "Please enter a valid HTTPS URL for ${invalidBranch.displayName}."
                                            } else {
                                                onSaveUrls(draftUrls.toMap())
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_save_urls_button")
                                    ) {
                                        Text(stringResource(R.string.settings_save))
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_script_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(320.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .verticalScroll(rememberScrollState())
                                            .horizontalScroll(rememberScrollState())
                                            .padding(14.dp)
                                    ) {
                                        Text(
                                            text = AppsScriptTemplate.CODE_GS,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = copiedBanner,
                                    enter = AppMotion.SmoothExpandEnter,
                                    exit = AppMotion.SmoothShrinkExit
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_script_copied),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                Button(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(AppsScriptTemplate.CODE_GS))
                                        copiedBanner = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("copy_apps_script_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.settings_copy_script))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
