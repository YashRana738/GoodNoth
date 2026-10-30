package dev.ntweaks.ui.screen

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun LockScreenScreen(module: ModuleState, open: (Page) -> Unit) {
    val ctx = LocalContext.current
    val active = module.service != null
    ListPage(stringResource(R.string.tab_lock)) {
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.lock_editor_title), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.lock_editor_body),
                        fontSize = 15.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    TextButton(
                        text = stringResource(R.string.lock_editor_open),
                        enabled = active,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).focusRing(gap = true),
                        onClick = {
                            runCatching { ctx.startActivity(Intent().setClassName(WALLPAPER, LOCK_EDITOR)) }
                        },
                    )
                    if (!active && !module.checking) Text(
                        stringResource(R.string.status_inactive_detail),
                        fontSize = 14.sp,
                        color = colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        item { SmallTitle(stringResource(R.string.lock_more), modifier = Modifier.padding(top = 12.dp)) }
        item {
            Card {
                ArrowPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.bottom_text),
                    summary = stringResource(R.string.bottom_text_summary),
                    enabled = active,
                    onClick = { open(Page.BOTTOM_TEXT) },
                )
            }
        }
    }
}

private const val WALLPAPER = "com.nothing.wallpaper"
private const val LOCK_EDITOR = "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity"
