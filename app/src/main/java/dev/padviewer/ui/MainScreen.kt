package dev.padviewer.ui

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.padviewer.Settings
import dev.padviewer.input.InputEngine
import dev.padviewer.overlay.OverlayService
import dev.padviewer.overlay.LedSync
import dev.padviewer.overlay.PadView
import dev.padviewer.overlay.PhotoStore
import dev.padviewer.shizuku.ShizukuBridge
import kotlin.math.roundToInt

private val DESIGNS = listOf(
    "ps4" to "PS4",
    "ps5" to "PS5",
    "xbox" to "Xbox",
    "vader" to "Vader 5 Pro",
)

private fun designLabel(id: String?) = DESIGNS.firstOrNull { it.first == id }?.second ?: "—"

@Composable
fun MainScreen(canDrawOverlays: Boolean) {
    var picking by remember { mutableStateOf<String?>(null) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("PadViewer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            PreviewCard()
            OverlayCard(canDrawOverlays)
            ShizukuCard()
            DesignCard()
            SizeCard()
            ColorCard(onPick = { picking = it })
            DisplayCard()
            RefreshCard()
            DevicesCard()
            Gap(24)
        }
    }
    picking?.let { which ->
        val initial = if (which == "pressed") Settings.pressedColor else Settings.effectiveAnalogColor
        ColorPickerDialog(
            title = if (which == "pressed") "押しているボタンの色" else "トリガー・スティックの色",
            initial = initial,
            onDismiss = { picking = null },
            onPick = {
                if (which == "pressed") Settings.pressedColor = it else Settings.analogColor = it
                picking = null
            },
        )
    }
}

@Composable
private fun PreviewCard() {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().background(Color(0xFF5A6470)).padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { PadView(it, live = true) },
                modifier = Modifier.fillMaxWidth().aspectRatio(1000f / 720f),
            )
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            val name = InputEngine.activeName
            Text(
                if (name != null) "表示中: $name" else "コントローラーを操作するとここに反映されます",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (InputEngine.status != InputEngine.Status.STREAMING) {
                Hint("Shizukuなしでも、このアプリを開いている間はプレビューが動きます。ゲーム中に表示するにはShizukuが必要です。")
            }
        }
    }
}

@Composable
private fun OverlayCard(canDrawOverlays: Boolean) {
    val context = LocalContext.current
    SectionCard("オーバーレイ") {
        if (!canDrawOverlays) {
            Hint("ほかのアプリの上に表示する許可が必要です。")
            Button(onClick = {
                context.startActivity(
                    Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")),
                )
            }, modifier = Modifier.fillMaxWidth()) { Text("表示の許可を開く") }
        } else if (OverlayService.running) {
            Button(onClick = { OverlayService.stop(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("オーバーレイを停止")
            }
        } else {
            Button(onClick = { OverlayService.start(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("オーバーレイを表示")
            }
        }
        SwitchRow(
            "位置をロック", Settings.locked, { Settings.locked = it },
            sub = if (Settings.locked) "タッチはオーバーレイを通り抜けて下のアプリに届きます"
            else "オーバーレイをドラッグで移動、ピンチで拡大縮小できます",
        )
        TextButton(onClick = {
            Settings.posX = -1
            Settings.posY = -1
        }) { Text("位置を初期値に戻す") }
    }
}

@Composable
private fun ShizukuCard() {
    val context = LocalContext.current
    SectionCard("Shizuku(ゲーム中の読み取り)") {
        val s = ShizukuBridge.state
        val text = when (s) {
            ShizukuBridge.State.NOT_INSTALLED -> "Shizukuが入っていません。ゲームの上でスティックやトリガーを読むために使います。"
            ShizukuBridge.State.NOT_RUNNING -> "Shizukuが起動していません。Shizukuアプリで「開始」してください(再起動のたびに必要です)。"
            ShizukuBridge.State.TOO_OLD -> "Shizukuが古いので更新してください。"
            ShizukuBridge.State.NO_PERMISSION -> "このアプリへのShizukuの許可が必要です。"
            ShizukuBridge.State.CONNECTING -> "接続しています…"
            ShizukuBridge.State.READY -> when (InputEngine.status) {
                InputEngine.Status.STREAMING -> {
                    val n = InputEngine.devices.size
                    if (n == 0) "接続済み(${ShizukuBridge.identity()})。コントローラーが見つかりません。"
                    else "接続済み(${ShizukuBridge.identity()})。${n}台のコントローラーを読み取り中。"
                }
                InputEngine.Status.SEARCHING -> "コントローラーを探しています…"
                InputEngine.Status.ERROR -> "読み取りに失敗しました"
                InputEngine.Status.NO_SHIZUKU -> "接続しています…"
            }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium)
        (InputEngine.error ?: ShizukuBridge.lastError)?.let { Hint(it, MaterialTheme.colorScheme.error) }
        when (s) {
            ShizukuBridge.State.NOT_INSTALLED -> FilledTonalButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            }) { Text("Shizukuを入手") }
            ShizukuBridge.State.NOT_RUNNING, ShizukuBridge.State.TOO_OLD -> FilledTonalButton(onClick = {
                context.packageManager.getLaunchIntentForPackage(ShizukuBridge.PACKAGE)?.let { context.startActivity(it) }
            }) { Text("Shizukuを開く") }
            ShizukuBridge.State.NO_PERMISSION -> FilledTonalButton(onClick = { ShizukuBridge.requestPermission() }) {
                Text("許可する")
            }
            else -> {}
        }
    }
}

@Composable
private fun DesignCard() {
    SectionCard("デザイン") {
        val modes = listOf(false to "シンプル", true to "実物の写真")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, (photo, label) ->
                SegmentedButton(
                    selected = Settings.photoMode == photo,
                    onClick = { Settings.photoMode = photo },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                ) { Text(label) }
            }
        }
        if (Settings.photoMode) PhotoImport()
        val auto = Settings.design == "auto"
        DesignOption(
            selected = auto,
            onClick = { Settings.design = "auto" },
            title = "自動(接続中のコントローラーに合わせる)",
            sub = "いまは ${designLabel(InputEngine.activeDesign ?: Settings.lastAutoDesign)}",
            preview = null,
        )
        DESIGNS.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (id, label) ->
                    DesignOption(
                        selected = Settings.design == id,
                        onClick = { Settings.design = id },
                        title = label,
                        sub = null,
                        preview = id,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        VaderLights()
    }
}

/** The Vader's lower LED strip, mirrored from Flydroid PAD. */
@Composable
private fun VaderLights() {
    SwitchRow(
        "Vader 5 ProのライトをFlydroid PADと同期", Settings.vaderLedSync, { Settings.vaderLedSync = it },
        sub = "下部のLEDラインを、コントローラーに設定されている光り方で表示します",
    )
    if (!Settings.vaderLedSync) return
    val a = LedSync.anim
    val text = when (LedSync.status) {
        LedSync.Status.UNAVAILABLE -> "Flydroid PADのライト設定を読めません。Flydroid PADを入れてShizukuを起動するか、Flydroid PADを最新版にしてください。読めない間は金色で表示します。"
        LedSync.Status.NO_DATA -> "Flydroid PADにライト設定がまだありません。Flydroid PADでコントローラーにつないで、プロファイルを読み込んでください。"
        LedSync.Status.SYNCED -> if (a != null) {
            val p = if (a.slot >= 0) "プロファイル${a.slot + 1}・" else ""
            val head = when {
                a.source == LedSync.Source.BACKUP -> "Flydroid PADが最後に読み込んだ設定を表示中: "
                a.connected -> "同期中: "
                else -> "同期中(最後に読み込んだ設定): "
            }
            head + p + LedSync.effectName(a.effect) + "・明るさ${a.brightness}%"
        } else ""
    }
    Hint(text)
}

/** Pick a photo per design; it is cut out along the traced outline and aligned automatically. */
@Composable
private fun PhotoImport() {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = pending
        pending = null
        if (uri == null || id == null) return@rememberLauncherForActivityResult
        busy = id
        error = null
        val app = context.applicationContext
        Thread {
            val err = PhotoStore.import(app, id, uri)
            Handler(Looper.getMainLooper()).post {
                busy = null
                error = err?.let { "読み込めませんでした: $it" }
            }
        }.start()
    }
    @Suppress("UNUSED_VARIABLE") val v = PhotoStore.version // recompose after import / delete
    Hint("正面から撮ったコントローラーの写真(背景は白)を選ぶと、形に合わせて切り抜いて、その上に入力を表示します。デザインの元になった写真と同じ画像なら位置はぴったり合います。写真は端末の中だけに保存されます。")
    DESIGNS.forEach { (id, label) ->
        val has = PhotoStore.has(context, id)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
                Hint(if (busy == id) "読み込み中…" else if (has) "読み込み済み" else "未設定(シンプル表示になります)")
            }
            if (has) TextButton(onClick = { PhotoStore.delete(context, id) }) { Text("削除") }
            FilledTonalButton(
                onClick = {
                    pending = id
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = busy == null,
            ) { Text(if (has) "選び直す" else "写真を選ぶ") }
        }
    }
    error?.let { Hint(it, MaterialTheme.colorScheme.error) }
}

@Composable
private fun DesignOption(
    selected: Boolean,
    onClick: () -> Unit,
    title: String,
    sub: String?,
    preview: String?,
    modifier: Modifier = Modifier,
) {
    val border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    OutlinedCard(modifier = modifier.fillMaxWidth().clickable(onClick = onClick), border = border,
        shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (preview != null) {
                AndroidView(
                    factory = { PadView(it, live = false).apply { fixedDesign = preview } },
                    modifier = Modifier.fillMaxWidth().aspectRatio(1000f / 720f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected, onClick = onClick)
                Column {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    if (sub != null) Hint(sub)
                }
            }
        }
    }
}

@Composable
private fun SizeCard() {
    SectionCard("大きさと透明度") {
        val dp = (OverlayService.BASE_WIDTH_DP * Settings.scale).roundToInt()
        SliderRow("大きさ", Settings.scale, 0.3f..2.5f, "${(Settings.scale * 100).roundToInt()}%(幅 ${dp}dp)",
            { Settings.scale = (it * 20).roundToInt() / 20f })
        SliderRow("不透明度", Settings.opacity, 0.2f..1f, "${(Settings.opacity * 100).roundToInt()}%",
            { Settings.opacity = (it * 20).roundToInt() / 20f })
        if (Settings.locked && Settings.opacity > 0.8f) {
            Hint("80%を超えると、Androidの仕様でオーバーレイと重なった部分のタッチがゲームに届かなくなります(コントローラー操作には影響しません)。")
        }
    }
}

@Composable
private fun ColorCard(onPick: (String) -> Unit) {
    SectionCard("色") {
        ColorRow("押しているボタン", Settings.pressedColor, { onPick("pressed") })
        SwitchRow("トリガー・スティックも同じ色", Settings.analogSameAsPressed, { Settings.analogSameAsPressed = it })
        ColorRow("トリガー・スティック", Settings.effectiveAnalogColor, { onPick("analog") },
            enabled = !Settings.analogSameAsPressed)
    }
}

@Composable
private fun DisplayCard() {
    SectionCard("表示") {
        SwitchRow("トリガーの押し込み量(%)を表示", Settings.triggerValues, { Settings.triggerValues = it })
        SwitchRow("背景プレート", Settings.plate, { Settings.plate = it }, sub = "明るいゲーム画面でも見やすくします")
        SliderRow("スティックのデッドゾーン(表示のみ)", Settings.deadzone, 0f..0.3f,
            "${(Settings.deadzone * 100).roundToInt()}%", { Settings.deadzone = (it * 100).roundToInt() / 100f })
    }
}

@Composable
private fun RefreshCard() {
    val view = LocalView.current
    val max = OverlayService.maxRefresh(view.display)
    SectionCard("リフレッシュレート") {
        val options = listOf(60 to "60Hz", 120 to "120Hz", 0 to "最大(${max}Hz)")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (hz, label) ->
                SegmentedButton(
                    selected = Settings.refreshHz == hz,
                    onClick = { Settings.refreshHz = hz },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    enabled = hz <= max,
                ) { Text(label) }
            }
        }
        Hint("入力が変わった次のフレームで描き直します。実際の上限は画面とゲーム側の設定(ゲームブースターなど)にも左右されます。")
        SwitchRow("描画fpsを表示", Settings.showFps, { Settings.showFps = it },
            sub = "確認用。表示中は毎フレーム描き直すので電池を使います")
    }
}

@Composable
private fun DevicesCard() {
    var details by remember { mutableStateOf(false) }
    SectionCard("コントローラー") {
        Row(
            Modifier.fillMaxWidth().clickable { Settings.device = "auto" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = Settings.device == "auto", onClick = { Settings.device = "auto" })
            Text("自動(最後に操作したもの)", style = MaterialTheme.typography.bodyMedium)
        }
        InputEngine.devices.forEach { d ->
            Row(
                Modifier.fillMaxWidth().clickable { Settings.device = d.key },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = Settings.device == d.key, onClick = { Settings.device = d.key })
                Column(Modifier.weight(1f)) {
                    Text(d.name, style = MaterialTheme.typography.bodyMedium)
                    Hint(
                        "%04x:%04x · %s%s".format(d.vendor, d.product, if (d.analogTriggers) "アナログトリガー" else "デジタルトリガー",
                            if (d.touchpad) " · タッチパッド" else ""),
                    )
                    if (details) {
                        Hint("${d.path}\n配列: ${d.layout}\n${d.mapping}")
                    }
                }
            }
        }
        if (InputEngine.devices.isEmpty() && InputEngine.status == InputEngine.Status.STREAMING) {
            Hint("見つかりません。接続してから「再スキャン」を押してください。")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { InputEngine.rescan() },
                enabled = ShizukuBridge.state == ShizukuBridge.State.READY) { Text("再スキャン") }
            TextButton(onClick = { details = !details }) { Text(if (details) "詳細を隠す" else "詳細") }
        }
    }
}
