package dev.ntweaks.ui.screen

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.BuildConfig
import dev.ntweaks.R
import dev.ntweaks.ui.FeatureStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun FeatureStatusScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var failed by remember { mutableStateOf<List<Pair<String, List<String>>>?>(null) }
    LaunchedEffect(Unit) {
        failed = withContext(Dispatchers.IO) { FeatureStatus.failed(ctx.getSharedPreferences("status", Context.MODE_PRIVATE).all) }
    }
    ListPage(stringResource(R.string.feature_status), onBack = onBack, bottom = false) {
        val f = failed
        when {
            f == null -> item { Line(stringResource(R.string.feature_status_loading)) }
            f.isEmpty() -> item { Line(stringResource(R.string.all_active)) }
            else -> {
                item { Line(stringResource(R.string.unsupported)) }
                f.forEach { (pkg, ids) ->
                    item {
                        Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(pkg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                ids.forEach { Text(it, fontSize = 14.sp, color = colorScheme.onSurfaceVariantSummary) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    ListPage(stringResource(R.string.about_title), onBack = onBack, bottom = false) {
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.app_name), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), fontSize = 15.sp, color = colorScheme.onSurfaceVariantSummary)
                    Text(stringResource(R.string.license), fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp))
                    Text(stringResource(R.string.credit_kernelsu), fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                    Text(stringResource(R.string.credit_miuix), fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun Line(text: String) = Text(text, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp, start = 8.dp, end = 8.dp))
