package dev.ntweaks.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.R
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun HomeScreen(module: ModuleState) {
    ListPage(stringResource(R.string.app_name)) {
        item { StatusCard(module) }
    }
}

/** Home's one large card: the accent while working, the error colours while the module isn't active. */
@Composable
private fun StatusCard(module: ModuleState) {
    val s = module.service
    val (container, content) = when {
        module.checking -> colorScheme.surfaceContainer to colorScheme.onSurfaceContainer
        s != null -> colorScheme.primaryContainer to colorScheme.onPrimaryContainer
        else -> colorScheme.errorContainer to colorScheme.onErrorContainer
    }
    Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.defaultColors(color = container, contentColor = content)) {
        Column(Modifier.padding(20.dp)) {
            val title = when {
                module.checking -> R.string.status_checking
                s != null -> R.string.status_working
                else -> R.string.status_inactive
            }
            Text(stringResource(title), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = content)
            val detail = when {
                module.checking -> null
                s != null -> module.framework?.let { stringResource(R.string.status_framework, it.name, it.version, it.api) }
                else -> stringResource(R.string.status_inactive_detail)
            }
            if (detail != null) Text(detail, fontSize = 15.sp, color = content, modifier = Modifier.padding(top = 6.dp))
            module.root?.let {
                Text(stringResource(if (it) R.string.root_granted else R.string.root_denied), fontSize = 15.sp, color = content, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}
