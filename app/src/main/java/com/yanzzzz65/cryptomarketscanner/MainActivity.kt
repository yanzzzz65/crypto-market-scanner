package com.yanzzzz65.cryptomarketscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CoinRow(
    val id: String,
    val name: String,
    val symbol: String,
    val price: Double?,
    val change: Double?,
    val volume: Double?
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
    var coins by remember { mutableStateOf<List<CoinRow>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var sortByVolume by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var lastUpdated by remember { mutableStateOf("Belum diperbarui") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                coins = withContext(Dispatchers.IO) { loadAllCoins() }
                lastUpdated = java.text.SimpleDateFormat(
                    "dd MMM yyyy, HH:mm:ss",
                    java.util.Locale.getDefault()
                ).format(java.util.Date())
            } catch (e: Exception) {
                error = "Gagal mengambil data: ${e.message ?: "periksa internet"}"
            } finally {
                loading = false
            }
        }
    }

    val visibleCoins = remember(coins, query, sortByVolume) {
        val filtered = coins.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.symbol.contains(query, ignoreCase = true)
        }
        if (sortByVolume) filtered.sortedByDescending { it.volume ?: 0.0 }
        else filtered.sortedByDescending { it.change ?: -999999.0 }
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Daftar aset dari CoinPaprika", style = MaterialTheme.typography.bodyMedium)
                Text("Pembaruan terakhir: $lastUpdated", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Cari nama atau simbol koin") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sortByVolume,
                        onClick = { sortByVolume = true },
                        label = { Text("Volume terbesar") }
                    )
                    FilterChip(
                        selected = !sortByVolume,
                        onClick = { sortByVolume = false },
                        label = { Text("Kenaikan 24 jam") }
                    )
                }
                Text("Menampilkan ${visibleCoins.size} dari ${coins.size} aset yang dimuat")
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visibleCoins, key = { it.id }) { coin ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${coin.name} (${coin.symbol})", style = MaterialTheme.typography.titleMedium)
                                Text("Harga: ${coin.price?.let { "$" + "%,.8f".format(it) } ?: "—"}")
                                Text("Perubahan 24 jam: ${coin.change?.let { "%+.2f%%".format(it) } ?: "—"}")
                                Text("Volume 24 jam: ${coin.volume?.let { "$" + "%,.0f".format(it) } ?: "—"}")
                            }
                        }
                    }
                }
                Text(
                    "Daftar mengikuti aset yang disediakan CoinPaprika; tidak mencakup setiap token di semua blockchain. Data agregat dapat tertunda dan bukan sinyal transaksi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

private fun loadAllCoins(): List<CoinRow> {
    val url = "https://api.coinpaprika.com/v1/tickers?quotes=USD"
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 20000
        readTimeout = 30000
        setRequestProperty("User-Agent", "CryptoMarketScannerAndroid/1.0")
    }
    try {
        if (connection.responseCode !in 200..299) {
            throw IllegalStateException("HTTP ${connection.responseCode}")
        }
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(body)
        val result = ArrayList<CoinRow>(array.length())
        for (i in 0 until array.length()) {
            val item: JSONObject = array.optJSONObject(i) ?: continue
            val usd = item.optJSONObject("quotes")?.optJSONObject("USD") ?: continue
            result.add(
                CoinRow(
                    id = item.optString("id", i.toString()),
                    name = item.optString("name", "Unknown"),
                    symbol = item.optString("symbol", "—"),
                    price = usd.optDouble("price").takeIf { !it.isNaN() },
                    change = usd.optDouble("percent_change_24h").takeIf { !it.isNaN() },
                    volume = usd.optDouble("volume_24h").takeIf { !it.isNaN() }
                )
            )
        }
        return result
    } finally {
        connection.disconnect()
    }
}
