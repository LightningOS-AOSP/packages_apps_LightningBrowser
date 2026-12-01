package com.lightning.browser.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.lightning.browser.R
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.components.ShapedIcon
import com.lightning.browser.ui.theme.ExpressiveShapes
import com.lightning.browser.ui.theme.LightningTheme

@Composable
fun AboutScreen(
    onOpenWebsite: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    val context = LocalContext.current
    var showLicenses by remember { mutableStateOf(false) }
    var showServices by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.about_title), onBack)
        Spacer(Modifier.height(24.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ShapedIcon(
                Icons.Filled.FlashOn,
                ExpressiveShapes.Cookie9,
                colors.primaryContainer,
                colors.onPrimaryContainer,
                size = 96.dp,
                iconSize = 44.dp,
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_version),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(32.dp))
        GroupedColumn(3) { i, shape ->
            when (i) {
                0 -> SettingsRow(
                    icon = Icons.Filled.Code,
                    title = stringResource(R.string.about_licenses),
                    summary = stringResource(R.string.about_licenses_summary),
                    onClick = { showLicenses = true },
                    shape = shape,
                    index = i,
                )
                1 -> SettingsRow(
                    icon = Icons.Filled.Cloud,
                    title = stringResource(R.string.about_services),
                    summary = stringResource(R.string.about_services_summary),
                    onClick = { showServices = true },
                    shape = shape,
                    index = i,
                )
                else -> SettingsRow(
                    icon = Icons.Filled.Public,
                    title = stringResource(R.string.about_website),
                    summary = stringResource(R.string.about_website_summary),
                    onClick = {
                        val website = context.getString(R.string.about_website_url)
                        onOpenWebsite(website)
                    },
                    shape = shape,
                    index = i,
                )
            }
        }
    }

    if (showLicenses) {
        val linkStyle = TextLinkStyles(
            style = SpanStyle(
                color = colors.primary,
                textDecoration = TextDecoration.Underline,
            ),
        )
        val annotatedLicenses = remember(colors.primary) {
            buildAnnotatedString {
                append("Lightning Browser is licensed under the Apache License 2.0.\n\n")
                append("Third party libraries and engines:\n\n")
                append("• AndroidX Compose, Activity, Lifecycle & WebKit (Apache 2.0)\n")
                append("• Kotlin & Kotlinx Coroutines (Apache 2.0)\n")
                append("• Android Framework WebView APIs (Apache 2.0)\n")
                append("• Bergamot Translator (MPL 2.0) & Marian NMT (MIT): WebAssembly translation engine. Source at ")
                withLink(
                    LinkAnnotation.Url(
                        url = "https://github.com/browsermt",
                        styles = linkStyle,
                        linkInteractionListener = {
                            showLicenses = false
                            onOpenWebsite("https://github.com/browsermt")
                        },
                    ),
                ) {
                    append("github.com/browsermt")
                }
                append("\n• Mozilla Translations Models (MPL 2.0): neural translation models. Source at ")
                withLink(
                    LinkAnnotation.Url(
                        url = "https://github.com/mozilla",
                        styles = linkStyle,
                        linkInteractionListener = {
                            showLicenses = false
                            onOpenWebsite("https://github.com/mozilla")
                        },
                    ),
                ) {
                    append("github.com/mozilla")
                }
                append("\n• StevenBlack Unified Hosts (MIT): ad blocking list. Source at ")
                withLink(
                    LinkAnnotation.Url(
                        url = "https://github.com/StevenBlack/hosts",
                        styles = linkStyle,
                        linkInteractionListener = {
                            showLicenses = false
                            onOpenWebsite("https://github.com/StevenBlack/hosts")
                        },
                    ),
                ) {
                    append("github.com/StevenBlack/hosts")
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) {
                    Text(stringResource(R.string.dns_custom_cancel), color = colors.primary)
                }
            },
            title = { Text(stringResource(R.string.about_licenses), color = colors.onSurface) },
            text = {
                Text(
                    text = annotatedLicenses,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            },
        )
    }

    if (showServices) {
        val linkStyle = TextLinkStyles(
            style = SpanStyle(
                color = colors.primary,
                textDecoration = TextDecoration.Underline,
            ),
        )
        val annotatedServices = remember(colors.primary) {
            buildAnnotatedString {
                append("External network services used for optional browser features:\n\n")
                append("• Wayback Machine: archived page fallback. Visit ")
                withLink(
                    LinkAnnotation.Url(
                        url = "https://archive.org/web",
                        styles = linkStyle,
                        linkInteractionListener = {
                            showServices = false
                            onOpenWebsite("https://archive.org/web")
                        },
                    ),
                ) {
                    append("archive.org")
                }
                append("\n• Cloudflare DNS: DNS over HTTPS resolver. Visit ")
                withLink(
                    LinkAnnotation.Url(
                        url = "https://cloudflare.com",
                        styles = linkStyle,
                        linkInteractionListener = {
                            showServices = false
                            onOpenWebsite("https://cloudflare.com")
                        },
                    ),
                ) {
                    append("cloudflare.com")
                }
                append("\n• Google Public DNS: DNS over HTTPS resolver. Visit ")
                withLink(
                    LinkAnnotation.Url(
                        url = "https://dns.google",
                        styles = linkStyle,
                        linkInteractionListener = {
                            showServices = false
                            onOpenWebsite("https://dns.google")
                        },
                    ),
                ) {
                    append("dns.google")
                }
                append("\n• Quad9 DNS: DNS over HTTPS resolver. Visit ")
                withLink(
                    LinkAnnotation.Url(
                        url = "https://quad9.net",
                        styles = linkStyle,
                        linkInteractionListener = {
                            showServices = false
                            onOpenWebsite("https://quad9.net")
                        },
                    ),
                ) {
                    append("quad9.net")
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showServices = false },
            confirmButton = {
                TextButton(onClick = { showServices = false }) {
                    Text(stringResource(R.string.dns_custom_cancel), color = colors.primary)
                }
            },
            title = { Text(stringResource(R.string.about_services), color = colors.onSurface) },
            text = {
                Text(
                    text = annotatedServices,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            },
        )
    }
}