package com.example.game.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.game.AlacamZones
import com.example.game.BusinessPoi
import com.example.game.PlayerPosition
import com.example.game.PropertyDoc
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.json.JSONArray
import org.json.JSONObject

private class AlacamBridge(
    private val mainHandler: Handler,
    private val enableCloudBridge: Boolean,
    private val onBuy: (String) -> Unit,
    private val onRent: (String) -> Unit,
    private val onRelease: (String) -> Unit,
    private val onRentTick: () -> Unit,
    private val onClaimJobReward: (String, String, Long, Long, String) -> Unit,
    private val onApplyJobPenalty: (String, String, Long, String) -> Unit,
    private val onClaimBusinessShift: () -> Unit,
    private val onBuyVehicle: (String, String) -> Unit,
    private val onSelectActiveVehicle: (String) -> Unit,
    private val onRefuelVehicle: (String, Int, String) -> Unit,
    private val onRepairVehicle: (String, Int, String) -> Unit,
    private val onSyncVehicleCondition: (String, Int, Int) -> Unit,
    private val onOpenMiniGames: (String, String, String, Long) -> Unit,
    private val onOverlayStateChanged: (Boolean) -> Unit
) {
    @JavascriptInterface
    fun openMiniGames(poiId: String, venueName: String, gameType: String, localBalance: Double) {
        mainHandler.post {
            onOpenMiniGames(poiId, venueName, gameType, localBalance.toLong().coerceAtLeast(0L))
        }
    }
    @JavascriptInterface
    fun buyProperty(propertyId: String) {
        if (propertyId.isBlank()) return
        mainHandler.post { onBuy(propertyId) }
    }

    @JavascriptInterface
    fun rentProperty(propertyId: String) {
        if (propertyId.isBlank()) return
        mainHandler.post { onRent(propertyId) }
    }

    @JavascriptInterface
    fun releaseProperty(propertyId: String) {
        if (propertyId.isBlank()) return
        mainHandler.post { onRelease(propertyId) }
    }

    @JavascriptInterface
    fun triggerRentTick() {
        mainHandler.post { onRentTick() }
    }

    @JavascriptInterface
    fun claimJobReward(jobId: String, jobType: String, reward: Double, bonus: Double, description: String) {
        if (jobId.isBlank()) return
        mainHandler.post { onClaimJobReward(jobId, jobType, reward.toLong(), bonus.toLong(), description) }
    }

    @JavascriptInterface
    fun applyJobPenalty(jobId: String, jobType: String, penalty: Double, description: String) {
        if (jobId.isBlank()) return
        mainHandler.post { onApplyJobPenalty(jobId, jobType, penalty.toLong(), description) }
    }

    @JavascriptInterface
    fun claimBusinessShiftIncome() {
        mainHandler.post { onClaimBusinessShift() }
    }

    @JavascriptInterface
    fun buyVehicle(vehicleId: String, txId: String) {
        if (vehicleId.isBlank() || txId.isBlank()) return
        mainHandler.post { onBuyVehicle(vehicleId, txId) }
    }

    @JavascriptInterface
    fun selectActiveVehicle(vehicleId: String) {
        if (vehicleId.isBlank()) return
        mainHandler.post { onSelectActiveVehicle(vehicleId) }
    }

    @JavascriptInterface
    fun refuelVehicle(vehicleId: String, currentFuel: Double, txId: String) {
        if (vehicleId.isBlank() || txId.isBlank()) return
        mainHandler.post { onRefuelVehicle(vehicleId, currentFuel.toInt().coerceIn(0, 100), txId) }
    }

    @JavascriptInterface
    fun repairVehicle(vehicleId: String, currentDamage: Double, txId: String) {
        if (vehicleId.isBlank() || txId.isBlank()) return
        mainHandler.post { onRepairVehicle(vehicleId, currentDamage.toInt().coerceIn(0, 100), txId) }
    }

    private val lastCondSync = mutableMapOf<String, Triple<Int, Int, Long>>()

    @JavascriptInterface
    fun syncVehicleCondition(vehicleId: String, fuel: Double, damage: Double) {
        if (vehicleId.isBlank()) return
        val clampedFuel = fuel.toInt().coerceIn(0, 100)
        val clampedDmg = damage.toInt().coerceIn(0, 100)
        val nowMs = System.currentTimeMillis()
        val prev = synchronized(lastCondSync) { lastCondSync[vehicleId] }
        val isEdge = clampedFuel == 0 || clampedDmg == 100 || (clampedFuel == 100 && clampedDmg == 0)
        if (!isEdge && prev != null) {
            if (nowMs - prev.third < 6_000L &&
                kotlin.math.abs(clampedFuel - prev.first) < 3 &&
                kotlin.math.abs(clampedDmg - prev.second) < 3
            ) {
                return
            }
        }
        synchronized(lastCondSync) {
            lastCondSync[vehicleId] = Triple(clampedFuel, clampedDmg, nowMs)
        }
        mainHandler.post {
            onSyncVehicleCondition(vehicleId, clampedFuel, clampedDmg)
        }
    }

    @JavascriptInterface
    fun setOverlayState(isOpen: Boolean) {
        mainHandler.post { onOverlayStateChanged(isOpen) }
    }
}

private fun PropertyDoc.toJsObject(): JSONObject = JSONObject().apply {
    put("id", id)
    put("displayName", displayName)
    put("category", category)
    put("version", version)
    put("nameVersion", effectiveNameVersion)
    put("isForSale", isForSale)
    put("isForRent", isForRent)
    put("themeBgHex", themeBgHex)
    put("themeFgHex", themeFgHex)
    put("ownerId", ownerId)
    put("ownerName", ownerName)
    put("tenantId", tenantId)
    put("tenantName", tenantName)
    put("salePrice", salePrice)
    put("weeklyRent", weeklyRent)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun World3DGameScreen(
    businesses: List<BusinessPoi>,
    modifier: Modifier = Modifier,
    properties: List<PropertyDoc> = emptyList(),
    walletBalance: Long = 25000L,
    lastShiftTickMs: Long = 0L,
    ownedVehicles: List<String> = emptyList(),
    activeVehicleId: String = "sedan_red",
    vehicleStates: Map<String, Map<String, Long>> = emptyMap(),
    currentUid: String = "",
    activeZoneId: String = AlacamZones.ZONE_MEYDAN,
    remotePlayers: List<PlayerPosition> = emptyList(),
    enableCloudBridge: Boolean = false,
    worldPaused: Boolean = false,
    singlePropertyUpdates: Flow<PropertyDoc> = emptyFlow(),
    toastMessages: Flow<String> = emptyFlow(),
    offlineMiniGameDeltas: Flow<Triple<Long, String, String>> = emptyFlow(),
    onBuyProperty: (String) -> Unit = {},
    onRentProperty: (String) -> Unit = {},
    onReleaseProperty: (String) -> Unit = {},
    onTriggerRentTick: () -> Unit = {},
    onClaimJobReward: (String, String, Long, Long, String) -> Unit = { _, _, _, _, _ -> },
    onApplyJobPenalty: (String, String, Long, String) -> Unit = { _, _, _, _ -> },
    onClaimBusinessShift: () -> Unit = {},
    onBuyVehicle: (String, String) -> Unit = { _, _ -> },
    onSelectActiveVehicle: (String) -> Unit = {},
    onRefuelVehicle: (String, Int, String) -> Unit = { _, _, _ -> },
    onRepairVehicle: (String, Int, String) -> Unit = { _, _, _ -> },
    onSyncVehicleCondition: (String, Int, Int) -> Unit = { _, _, _ -> },
    onOpenMiniGames: (String, String, String, Long) -> Unit = { _, _, _, _ -> },
    onExitLocalPreview: (() -> Unit)? = null
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }
    var jsOverlayOpen by remember { mutableStateOf(false) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableStateOf(0) }

    val latestBuy by rememberUpdatedState(onBuyProperty)
    val latestRent by rememberUpdatedState(onRentProperty)
    val latestRelease by rememberUpdatedState(onReleaseProperty)
    val latestRentTick by rememberUpdatedState(onTriggerRentTick)
    val latestJobReward by rememberUpdatedState(onClaimJobReward)
    val latestJobPenalty by rememberUpdatedState(onApplyJobPenalty)
    val latestClaimShift by rememberUpdatedState(onClaimBusinessShift)
    val latestBuyVehicle by rememberUpdatedState(onBuyVehicle)
    val latestSelectActiveVehicle by rememberUpdatedState(onSelectActiveVehicle)
    val latestRefuelVehicle by rememberUpdatedState(onRefuelVehicle)
    val latestRepairVehicle by rememberUpdatedState(onRepairVehicle)
    val latestSyncVehicleCondition by rememberUpdatedState(onSyncVehicleCondition)
    val latestOpenMiniGames by rememberUpdatedState(onOpenMiniGames)
    val latestWorldPaused by rememberUpdatedState(worldPaused)
    val lifecycleOwner = LocalLifecycleOwner.current

    // Lifecycle-aware pause/resume so backgrounding/screen-off stops WebGL rAF & flushes vehicle state
    DisposableEffect(lifecycleOwner, webViewRef, pageLoaded) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (pageLoaded) {
                        wv.evaluateJavascript(
                            "window.flushVehicleCondition && window.flushVehicleCondition(); window.setWorldPaused && window.setWorldPaused(true);",
                            null
                        )
                    }
                    wv.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    wv.onResume()
                    if (pageLoaded && !latestWorldPaused) {
                        wv.evaluateJavascript("window.setWorldPaused && window.setWorldPaused(false);", null)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pause/resume 3D WebGL tick loop & flush condition when entering/leaving MiniGameOverlay
    LaunchedEffect(pageLoaded, worldPaused) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageLoaded) return@LaunchedEffect
        if (worldPaused) {
            wv.evaluateJavascript("window.flushVehicleCondition && window.flushVehicleCondition();", null)
        }
        wv.evaluateJavascript("window.setWorldPaused && window.setWorldPaused($worldPaused);", null)
    }

    // Forward zone-scoped AOI remote players into the WebGL scene
    LaunchedEffect(pageLoaded, enableCloudBridge, activeZoneId, remotePlayers) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageLoaded || !enableCloudBridge) return@LaunchedEffect
        val arr = JSONArray().apply {
            remotePlayers.take(16).forEach { p ->
                put(
                    JSONObject().apply {
                        put("id", p.userId)
                        put("name", p.displayName)
                        put("x", p.posX)
                        put("y", p.posY)
                        put("headingDeg", p.headingDeg)
                        put("vehicleType", p.vehicleType)
                        put("roomId", p.roomId)
                    }
                )
            }
        }
        wv.evaluateJavascript(
            "window.setRemotePlayers && window.setRemotePlayers($arr, ${JSONObject.quote(activeZoneId)});",
            null
        )
    }

    // Mirror offline MiniGameOverlay balance changes into localStorage (alacam55_eco_v2)
    LaunchedEffect(pageLoaded, enableCloudBridge, offlineMiniGameDeltas) {
        if (!pageLoaded || enableCloudBridge) return@LaunchedEffect
        offlineMiniGameDeltas.collect { (delta, txType, desc) ->
            val wv = webViewRef ?: return@collect
            wv.evaluateJavascript(
                "window.applyOfflineMiniGameDelta && window.applyOfflineMiniGameDelta($delta, ${JSONObject.quote(txType)}, ${JSONObject.quote(desc)});",
                null
            )
        }
    }

    // ModalStack-compatible BackHandler: forwards back press to close JS modals or collapse active job HUD
    BackHandler(enabled = jsOverlayOpen && !worldPaused) {
        webViewRef?.evaluateJavascript("window.handleBackPress && window.handleBackPress();") { result ->
            if (result != "true") jsOverlayOpen = false
        }
    }

    // Sync wallet balance, shift cooldown timestamp, property states & garage condition
    LaunchedEffect(
        pageLoaded,
        enableCloudBridge,
        walletBalance,
        lastShiftTickMs,
        currentUid,
        properties,
        ownedVehicles,
        activeVehicleId,
        vehicleStates
    ) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageLoaded || !enableCloudBridge) return@LaunchedEffect
        val arr = JSONArray().apply {
            properties.forEach { put(it.toJsObject()) }
        }
        val garageJson = JSONObject().apply {
            put("ownedVehicles", JSONArray().apply { ownedVehicles.forEach { put(it) } })
            put("activeVehicleId", activeVehicleId)
            put(
                "vehicleStates",
                JSONObject().apply {
                    vehicleStates.forEach { (vid, st) ->
                        put(
                            vid,
                            JSONObject().apply {
                                put("fuel", st["fuel"] ?: 100L)
                                put("damage", st["damage"] ?: 0L)
                            }
                        )
                    }
                }
            )
        }
        val safeUid = JSONObject.quote(currentUid)
        wv.evaluateJavascript(
            "window.syncEconomyState && window.syncEconomyState($walletBalance, $safeUid, $arr, $lastShiftTickMs, $garageJson);",
            null
        )
    }

    // Push live dynamic business signboard name changes (Admin panel compatibility)
    LaunchedEffect(pageLoaded, enableCloudBridge, businesses) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageLoaded || !enableCloudBridge || businesses.isEmpty()) return@LaunchedEffect
        val jsonArray = JSONArray().apply {
            businesses.forEach { poi ->
                put(
                    JSONObject().apply {
                        put("id", poi.id)
                        put("displayName", poi.displayName)
                        put("nameVersion", poi.nameVersion)
                        put("themeBgHex", poi.themeBgHex)
                        put("themeFgHex", poi.themeFgHex)
                    }
                )
            }
        }
        wv.evaluateJavascript("window.syncBusinesses && window.syncBusinesses($jsonArray);", null)
    }

    // Single-POI signboard delta update — NEVER rebuilds the entire scene
    LaunchedEffect(pageLoaded, enableCloudBridge, singlePropertyUpdates) {
        if (!pageLoaded || !enableCloudBridge) return@LaunchedEffect
        singlePropertyUpdates.collect { updated ->
            val wv = webViewRef ?: return@collect
            wv.evaluateJavascript("window.updatePropertySign && window.updatePropertySign(${updated.toJsObject()});", null)
        }
    }

    // Mirror transaction feedback toast inside WebGL HUD
    LaunchedEffect(pageLoaded, enableCloudBridge, toastMessages) {
        if (!pageLoaded || !enableCloudBridge) return@LaunchedEffect
        toastMessages.collect { msg ->
            val wv = webViewRef ?: return@collect
            wv.evaluateJavascript("window.showGameToast && window.showGameToast(${JSONObject.quote(msg)});", null)
        }
    }

    DisposableEffect(reloadNonce) {
        onDispose {
            pageLoaded = false
            jsOverlayOpen = false
            webViewRef?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.removeJavascriptInterface("AndroidGame")
                    wv.onPause()
                    wv.removeAllViews()
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (rendererCrashed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "3D sahne yeniden başlatılmalı",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Cihazın grafik motoru beklenmedik şekilde sıfırlandı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        rendererCrashed = false
                        reloadNonce += 1
                    },
                    modifier = Modifier.testTag("reload_3d_scene_btn")
                ) {
                    Text("Sahneyi Yeniden Başlat")
                }
            }
        } else {
            key(reloadNonce) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("world_3d_webview"),
                    factory = { ctx ->
                        val mainHandler = Handler(Looper.getMainLooper())
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(AndroidColor.parseColor("#0B151E"))
                            overScrollMode = View.OVER_SCROLL_NEVER
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = true
                                cacheMode = WebSettings.LOAD_NO_CACHE
                                mediaPlaybackRequiresUserGesture = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                setSupportZoom(false)
                            }
                            addJavascriptInterface(
                                AlacamBridge(
                                    mainHandler = mainHandler,
                                    enableCloudBridge = enableCloudBridge,
                                    onBuy = { if (enableCloudBridge) latestBuy(it) },
                                    onRent = { if (enableCloudBridge) latestRent(it) },
                                    onRelease = { if (enableCloudBridge) latestRelease(it) },
                                    onRentTick = { if (enableCloudBridge) latestRentTick() },
                                    onClaimJobReward = { id, type, reward, bonus, desc ->
                                        if (enableCloudBridge) latestJobReward(id, type, reward, bonus, desc)
                                    },
                                    onApplyJobPenalty = { id, type, penalty, desc ->
                                        if (enableCloudBridge) latestJobPenalty(id, type, penalty, desc)
                                    },
                                    onClaimBusinessShift = { if (enableCloudBridge) latestClaimShift() },
                                    onBuyVehicle = { vid, txId -> if (enableCloudBridge) latestBuyVehicle(vid, txId) },
                                    onSelectActiveVehicle = { vid -> if (enableCloudBridge) latestSelectActiveVehicle(vid) },
                                    onRefuelVehicle = { vid, fuel, txId -> if (enableCloudBridge) latestRefuelVehicle(vid, fuel, txId) },
                                    onRepairVehicle = { vid, dmg, txId -> if (enableCloudBridge) latestRepairVehicle(vid, dmg, txId) },
                                    onSyncVehicleCondition = { vid, fuel, dmg -> if (enableCloudBridge) latestSyncVehicleCondition(vid, fuel, dmg) },
                                    onOpenMiniGames = { poiId, venueName, gameType, localBal ->
                                        latestOpenMiniGames(poiId, venueName, gameType, localBal)
                                    },
                                    onOverlayStateChanged = { jsOverlayOpen = it }
                                ),
                                "AndroidGame"
                            )
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    pageLoaded = true
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        pageLoaded = false
                                        jsOverlayOpen = false
                                        runCatching {
                                            view?.stopLoading()
                                            view?.removeJavascriptInterface("AndroidGame")
                                            view?.removeAllViews()
                                            view?.destroy()
                                        }
                                        webViewRef = null
                                        rendererCrashed = true
                                        return true
                                    }
                                    return super.onRenderProcessGone(view, detail)
                                }
                            }
                            loadUrl("file:///android_asset/alacam3d/index.html")
                            webViewRef = this
                        }
                    }
                )
            }
        }

        if (onExitLocalPreview != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
            ) {
                TextButton(
                    onClick = onExitLocalPreview,
                    modifier = Modifier.testTag("exit_local_preview_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Giriş ekranına dön",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = " Google Girişi",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
