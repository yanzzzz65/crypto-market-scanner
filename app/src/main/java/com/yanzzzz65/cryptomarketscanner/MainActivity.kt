package com.yanzzzz65.cryptomarketscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CoinRow(
    val symbol: String,
    val name: String,
    val price: Double?,
    val change: Double?,
    val volume: Double?,
    val note: String? = null
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ScannerScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen() {
    val symbols = listOf("BTC", "ETH", "VELVET", "ASTER", "STRK")
    var rows by remember { mutableStateOf(symbols.map { CoinRow(it, it, null, null, null, "Belum dimuat") }) }
    var loading by remember { mutableStateOf(false) }
    var lastUpdated by remember { mutableStateOf("Belum diperbarui") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                rows = withContext(Dispatchers.IO) { loadCoins(symbols) }
                lastUpdated = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
            } catch (e: Exception) {
                error = "Gagal mengambil data: ${e.message ?: "periksa koneksi internet"}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Crypto Market Scanner") },
                    actions = {
                        TextButton(onClick = { refresh() }, enabled = !loading) {
                            Text(if (loading) "Memuat..." else "Perbarui")
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Harga, perubahan, dan volume pasar • USD", style = MaterialTheme.typography.bodyMedium)
                Text("Pembaruan terakhir: $lastUpdated", style = MaterialTheme.typography.bodySmall)
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(rows) { coin ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("${coin.name} (${coin.symbol})", style = MaterialTheme.typography.titleMedium)
                                if (coin.price != null) {
                                    Text("Harga: $${"%,.8f".format(coin.price)}")
                                    Text("Perubahan 24 jam: ${coin.change?.let { "%+.2f%%".format(it) } ?: "—"}")
                                    Text("Volume 24 jam: $${coin.volume?.let { "%,.0f".format(it) } ?: "—"}")
                                } else {
                                    Text(coin.note ?: "Data belum tersedia", color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }
                Text(
                    "Data agregat CoinPaprika; bukan harga real-time bursa dan bukan sinyal transaksi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

private fun requestJson(address: String): JSONObject {
    val connection = (URL(address).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 20000
        setRequestProperty("User-Agent", "CryptoMarketScannerAndroid/1.0")
    }
    try {
        if (connection.responseCode !in 200..299) {
            throw IllegalStateException("HTTP ${connection.responseCode}")
        }
        return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }
}

private fun loadCoins(symbols: List<String>): List<CoinRow> {
    return symbols.map { symbol ->
        try {
            val query = URLEncoder.encode(symbol, "UTF-8")
            val search = requestJson("https://api.coinpaprika.com/v1/search/?q=$query&c=currencies")
            val currencies = search.optJSONArray("currencies")
            var coinId: String? = null
            var coinName = symbol
            if (currencies != null) {
                for (i in 0 until currencies.length()) {
                    val item = currencies.optJSONObject(i) ?: continue
                    if (item.optString("symbol").equals(symbol, ignoreCase = true) &&
                        item.optBoolean("is_active", true)) {
                        coinId = item.optString("id").takeIf { it.isNotBlank() }
                        coinName = item.optString("name", symbol)
                        break
                    }
                }
            }
            if (coinId == null) {
                CoinRow(symbol, symbol, null, null, null, "Tidak ditemukan di katalog")
            } else {
                val ticker = requestJson("https://api.coinpaprika.com/v1/tickers/$coinId?quotes=USD")
                val usd = ticker.getJSONObject("quotes").getJSONObject("USD")
                CoinRow(
                    symbol = symbol,
                    name = ticker.optString("name", coinName),
                    price = usd.optDouble("price").takeIf { !it.isNaN() },
                    change = usd.optDouble("percent_change_24h").takeIf { !it.isNaN() },
                    volume = usd.optDouble("volume_24h").takeIf { !it.isNaN() }
                )
            }
        } catch (e: Exception) {
            CoinRow(symbol, symbol, null, null, null, "Tidak tersedia: ${e.message ?: "kesalahan API"}")
        }
    }
}
