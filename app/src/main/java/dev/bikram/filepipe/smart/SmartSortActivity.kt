package dev.bikram.filepipe.smart

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Review screen: shows where each file would go, then copies the approved ones. */
class SmartSortActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme { Surface(Modifier.fillMaxSize()) { Screen() } }
            }
        }
    }

    private fun hasAllFilesAccess() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    private fun openAllFilesSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                    .setData(Uri.parse("package:$packageName"))
            )
        }
    }

    @Composable
    private fun Screen() {
        val scope = rememberCoroutineScope()
        var base by remember { mutableStateOf("/storage/emulated/0/Download/TestKit") }
        var status by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        val plan = remember { mutableStateListOf<Planned>() }
        val checked = remember { mutableStateListOf<Boolean>() }

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("مُرتِّب: مراجعة قبل النسخ", style = MaterialTheme.typography.titleLarge)
            Text("يقرأ folders.txt من المجلد التالي، ويفحص المجلد testIn بداخله، وينسخ إلى Sorted. لا يحذف الأصول.")
            OutlinedTextField(base, { base = it }, label = { Text("مجلد الاختبار") }, modifier = Modifier.fillMaxWidth())

            if (!hasAllFilesAccess()) {
                Button({ openAllFilesSettings() }) { Text("امنح إذن الوصول لكل الملفات") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = {
                    scope.launch {
                        busy = true
                        status = withContext(Dispatchers.IO) {
                            runCatching {
                                val cfg = File(base, "folders.txt")
                                if (!cfg.exists()) return@runCatching "لا يوجد folders.txt في $base"
                                val items = SmartSortEngine.plan(File(base, "testIn"), SmartClassifier(cfg.readText()))
                                plan.clear(); plan.addAll(items)
                                checked.clear(); checked.addAll(items.map { it.decision is Decision.Move })
                                "تم فحص ${items.size} ملفاً"
                            }.getOrElse { "خطأ: ${it.message}" }
                        }
                        busy = false
                    }
                }) { Text("افحص") }

                Button(enabled = !busy && plan.isNotEmpty(), onClick = {
                    scope.launch {
                        busy = true
                        status = withContext(Dispatchers.IO) {
                            runCatching {
                                val chosen = plan.filterIndexed { i, _ -> checked.getOrElse(i) { false } }
                                val n = SmartSortEngine.copyAll(chosen, File(base, "Sorted")).size
                                "تم نسخ $n ملفاً إلى Sorted"
                            }.getOrElse { "خطأ: ${it.message}" }
                        }
                        busy = false
                    }
                }) { Text("انسخ المحدد") }

                OutlinedButton(enabled = !busy, onClick = {
                    scope.launch {
                        busy = true
                        status = withContext(Dispatchers.IO) {
                            runCatching { "تم التراجع عن ${SmartSortEngine.undoLast(File(base, "Sorted"))} نسخة" }
                                .getOrElse { "خطأ: ${it.message}" }
                        }
                        busy = false
                    }
                }) { Text("تراجع") }
            }
            if (status.isNotEmpty()) Text(status, color = MaterialTheme.colorScheme.primary)

            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(plan.size) { i ->
                    val p = plan[i]
                    val d = p.decision
                    Row(Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = checked.getOrElse(i) { false },
                            enabled = d is Decision.Move,
                            onCheckedChange = { checked[i] = it },
                        )
                        Column {
                            Text(p.file.name)
                            Text(
                                when (d) {
                                    is Decision.Move -> "← ${d.folder}"
                                    is Decision.Review -> "للمراجعة: ${d.reason}"
                                    Decision.Keep -> "يبقى مكانه"
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
