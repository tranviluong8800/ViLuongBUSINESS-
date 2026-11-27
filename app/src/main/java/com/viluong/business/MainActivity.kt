package com.viluong.business

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CalendarContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil

private val ZaloBlue = Color(0xFF0068FF)
private val ZaloCyan = Color(0xFF00B4FF)
private val InkDark = Color(0xFF0B1B32)
private val MutedText = Color(0xFF475569)
private val GlassSurface = Color(0xD9FFFFFF)
private val GlassBorder = Color(0xE6FFFFFF)
private val WarningYellow = Color(0xFFF59E0B)
private val WarningBg = Color(0xFFFFFBEB)
private val DangerRed = Color(0xFFDC2626)
private val SuccessGreen = Color(0xFF059669)

enum class ScheduleType {
    HANDOVER,
    WARRANTY,
}

data class MachineScheduleEvent(
    val orderId: String,
    val machineName: String,
    val customerName: String,
    val eventType: ScheduleType,
    val startTimeMillis: Long,
    val endTimeMillis: Long = startTimeMillis + 60L * 60L * 1000L,
    val notes: String = "",
)

data class Product(
    val id: String,
    val name: String,
    val model: String,
    val sellPrice: Long,
    val stockQty: Int,
    val warrantyMonths: Int,
)

data class Customer(
    val id: String,
    val name: String,
    val phone: String,
    val address: String,
    val notes: String = "",
)

data class OrderItem(
    val productId: String,
    val machineName: String,
    val model: String,
    val quantity: Int,
    val unitPrice: Long,
    val warrantyMonths: Int,
)

data class Order(
    val id: String,
    val orderCode: String,
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val items: List<OrderItem>,
    val shippingFee: Long,
    val depositAmount: Long,
    val notes: String,
    val createdAt: Long,
    val handoverTimeMillis: Long,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val pendingSync: Boolean = false,
) {
    val subtotal: Long
        get() = items.sumOf { it.quantity.coerceAtLeast(1) * it.unitPrice.coerceAtLeast(0L) }

    val totalAmount: Long
        get() = subtotal + shippingFee.coerceAtLeast(0L)

    val remainingDebt: Long
        get() = (totalAmount - depositAmount.coerceAtLeast(0L)).coerceAtLeast(0L)
}

data class WarrantyStatusInfo(
    val expiryTimeMillis: Long,
    val daysRemaining: Int,
    val isActive: Boolean,
    val isExpiringSoon: Boolean,
)

object FormatUtils {
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    fun formatVnd(amount: Long): String {
        return "${formatDotThousands(amount)} VND"
    }

    fun formatDotThousands(amount: Long): String {
        val symbols = DecimalFormatSymbols(Locale("vi", "VN")).apply {
            groupingSeparator = '.'
        }
        return DecimalFormat("#,###", symbols).format(amount.coerceAtLeast(0L))
    }

    fun formatDateVN(millis: Long): String {
        return SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).format(Date(millis))
    }

    fun formatDateTimeVN(millis: Long): String {
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(millis))
    }

    fun calculateWarrantyExpiryMillis(handoverTimeMillis: Long, warrantyMonths: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = handoverTimeMillis
            add(Calendar.MONTH, warrantyMonths.coerceAtLeast(0))
        }
        return cal.timeInMillis
    }

    fun calculateWarrantyStatus(
        handoverTimeMillis: Long,
        warrantyMonths: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): WarrantyStatusInfo {
        val safeMonths = warrantyMonths.coerceAtLeast(0)
        val expiryMillis = calculateWarrantyExpiryMillis(handoverTimeMillis, safeMonths)

        val todayMidnight = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val expiryMidnight = Calendar.getInstance().apply {
            timeInMillis = expiryMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val daysRemaining = ceil((expiryMidnight - todayMidnight).toDouble() / MILLIS_PER_DAY).toInt()
        return WarrantyStatusInfo(
            expiryTimeMillis = expiryMillis,
            daysRemaining = daysRemaining,
            isActive = safeMonths > 0 && daysRemaining >= 0,
            isExpiringSoon = safeMonths > 0 && daysRemaining in 0..29,
        )
    }
}

object CalendarSyncHelper {
    fun buildTitle(event: MachineScheduleEvent): String {
        val tag = if (event.eventType == ScheduleType.HANDOVER) "[BAN GIAO]" else "[BAO HANH]"
        return "$tag ${event.machineName} - ${event.customerName}"
    }

    fun buildDescription(event: MachineScheduleEvent): String {
        val lines = mutableListOf(
            "Ma don: ${event.orderId}",
            "May: ${event.machineName}",
            "Khach hang: ${event.customerName}",
        )
        if (event.notes.isNotBlank()) {
            lines.add("Ghi chu: ${event.notes.trim()}")
        }
        return lines.joinToString("\n")
    }

    fun launchCalendarIntent(context: Context, event: MachineScheduleEvent): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, buildTitle(event))
                putExtra(CalendarContract.Events.DESCRIPTION, buildDescription(event))
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startTimeMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endTimeMillis)
                putExtra(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(IllegalStateException("Khong tim thay ung dung Google Lich tren thiet bi.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun hasCalendarPermission(context: Context): Boolean {
        val readOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        val writeOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        return readOk && writeOk
    }

    fun insertViaContentResolver(context: Context, event: MachineScheduleEvent): Result<Long> {
        if (!hasCalendarPermission(context)) {
            return Result.failure(SecurityException("Chua co quyen READ_CALENDAR / WRITE_CALENDAR."))
        }

        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND ${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val args = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        val calendarId = runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Calendars.IS_PRIMARY} DESC",
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getLong(cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID))
                } else {
                    null
                }
            }
        }.getOrNull() ?: return Result.failure(
            IllegalStateException("Khong tim thay tai khoan Google Lich kha dung tren may."),
        )

        return runCatching {
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, buildTitle(event))
                put(CalendarContract.Events.DESCRIPTION, buildDescription(event))
                put(CalendarContract.Events.DTSTART, event.startTimeMillis)
                put(CalendarContract.Events.DTEND, event.endTimeMillis)
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: throw IllegalStateException("Khong the ghi su kien vao Google Lich.")
            uri.lastPathSegment?.toLongOrNull() ?: 1L
        }
    }
}

object ZipUtils {
    private const val BUFFER_SIZE = 8192

    fun createZipFromFiles(files: List<File>, outputZipFile: File): Result<File> {
        return runCatching {
            val validFiles = files.filter { it.exists() && it.isFile && it.canRead() }
            require(validFiles.isNotEmpty()) { "Khong co file hop le de nen." }
            outputZipFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val used = HashSet<String>()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZipFile), BUFFER_SIZE)).use { zos ->
                val buffer = ByteArray(BUFFER_SIZE)
                for (file in validFiles) {
                    runCatching {
                        val name = uniqueName(file.name, used)
                        writeEntry(zos, file, name, buffer)
                    }
                }
            }
            outputZipFile
        }
    }

    fun createZipFromDirectory(sourceDir: File, outputZipFile: File): Result<File> {
        return runCatching {
            require(sourceDir.exists() && sourceDir.isDirectory) { "Thu muc nguon khong ton tai." }
            outputZipFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val root = sourceDir.canonicalFile.toPath()
            val outPath = outputZipFile.canonicalPath
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZipFile), BUFFER_SIZE)).use { zos ->
                val buffer = ByteArray(BUFFER_SIZE)
                sourceDir.walkTopDown()
                    .filter { it.isFile && it.canRead() && it.canonicalPath != outPath }
                    .forEach { file ->
                        runCatching {
                            val rel = root.relativize(file.canonicalFile.toPath())
                                .toString()
                                .replace(File.separatorChar, '/')
                            if (rel.isNotBlank()) writeEntry(zos, file, rel, buffer)
                        }
                    }
            }
            outputZipFile
        }
    }

    private fun writeEntry(
        zos: ZipOutputStream,
        file: File,
        entryName: String,
        buffer: ByteArray,
    ) {
        zos.putNextEntry(ZipEntry(entryName).apply { time = file.lastModified() })
        try {
            BufferedInputStream(FileInputStream(file), BUFFER_SIZE).use { bis ->
                var count = bis.read(buffer)
                while (count != -1) {
                    zos.write(buffer, 0, count)
                    count = bis.read(buffer)
                }
            }
        } finally {
            zos.closeEntry()
        }
    }

    private fun uniqueName(name: String, used: MutableSet<String>): String {
        if (used.add(name)) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = "${base}_$i$ext"
            if (used.add(candidate)) return candidate
            i++
        }
    }
}

object OfflineStore {
    private const val PREF_NAME = "viluong_offline_store"
    private const val KEY_JSON = "workspace_json"

    fun loadOrSeed(
        context: Context,
        products: MutableList<Product>,
        customers: MutableList<Customer>,
        orders: MutableList<Order>,
    ) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        if (raw.isNullOrBlank()) {
            seedDefaults(products, customers, orders)
            save(context, products, customers, orders)
            return
        }
        runCatching {
            val root = JSONObject(raw)
            products.clear()
            val pArr = root.optJSONArray("products") ?: JSONArray()
            for (i in 0 until pArr.length()) {
                val o = pArr.getJSONObject(i)
                products.add(
                    Product(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        model = o.getString("model"),
                        sellPrice = o.getLong("sellPrice"),
                        stockQty = o.getInt("stockQty"),
                        warrantyMonths = o.getInt("warrantyMonths"),
                    ),
                )
            }
            customers.clear()
            val cArr = root.optJSONArray("customers") ?: JSONArray()
            for (i in 0 until cArr.length()) {
                val o = cArr.getJSONObject(i)
                customers.add(
                    Customer(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        phone = o.optString("phone", ""),
                        address = o.optString("address", ""),
                        notes = o.optString("notes", ""),
                    ),
                )
            }
            orders.clear()
            val oArr = root.optJSONArray("orders") ?: JSONArray()
            for (i in 0 until oArr.length()) {
                val o = oArr.getJSONObject(i)
                val itemsArr = o.optJSONArray("items") ?: JSONArray()
                val itemsList = mutableListOf<OrderItem>()
                for (j in 0 until itemsArr.length()) {
                    val it = itemsArr.getJSONObject(j)
                    itemsList.add(
                        OrderItem(
                            productId = it.getString("productId"),
                            machineName = it.getString("machineName"),
                            model = it.optString("model", ""),
                            quantity = it.getInt("quantity"),
                            unitPrice = it.getLong("unitPrice"),
                            warrantyMonths = it.getInt("warrantyMonths"),
                        ),
                    )
                }
                orders.add(
                    Order(
                        id = o.getString("id"),
                        orderCode = o.getString("orderCode"),
                        customerId = o.getString("customerId"),
                        customerName = o.getString("customerName"),
                        customerPhone = o.optString("customerPhone", ""),
                        items = itemsList,
                        shippingFee = o.optLong("shippingFee", 0L),
                        depositAmount = o.optLong("depositAmount", 0L),
                        notes = o.optString("notes", ""),
                        createdAt = o.getLong("createdAt"),
                        handoverTimeMillis = o.getLong("handoverTimeMillis"),
                        isDeleted = o.optBoolean("isDeleted", false),
                        deletedAt = if (o.has("deletedAt") && !o.isNull("deletedAt")) o.getLong("deletedAt") else null,
                        pendingSync = o.optBoolean("pendingSync", false),
                    ),
                )
            }
        }.onFailure {
            seedDefaults(products, customers, orders)
        }
    }

    fun save(
        context: Context,
        products: List<Product>,
        customers: List<Customer>,
        orders: List<Order>,
    ) {
        val root = JSONObject()
        root.put(
            "products",
            JSONArray().apply {
                products.forEach { p ->
                    put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("model", p.model)
                            put("sellPrice", p.sellPrice)
                            put("stockQty", p.stockQty)
                            put("warrantyMonths", p.warrantyMonths)
                        },
                    )
                }
            },
        )
        root.put(
            "customers",
            JSONArray().apply {
                customers.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("phone", c.phone)
                            put("address", c.address)
                            put("notes", c.notes)
                        },
                    )
                }
            },
        )
        root.put(
            "orders",
            JSONArray().apply {
                orders.forEach { ord ->
                    put(
                        JSONObject().apply {
                            put("id", ord.id)
                            put("orderCode", ord.orderCode)
                            put("customerId", ord.customerId)
                            put("customerName", ord.customerName)
                            put("customerPhone", ord.customerPhone)
                            put("shippingFee", ord.shippingFee)
                            put("depositAmount", ord.depositAmount)
                            put("notes", ord.notes)
                            put("createdAt", ord.createdAt)
                            put("handoverTimeMillis", ord.handoverTimeMillis)
                            put("isDeleted", ord.isDeleted)
                            if (ord.deletedAt != null) put("deletedAt", ord.deletedAt)
                            put("pendingSync", ord.pendingSync)
                            put(
                                "items",
                                JSONArray().apply {
                                    ord.items.forEach { it ->
                                        put(
                                            JSONObject().apply {
                                                put("productId", it.productId)
                                                put("machineName", it.machineName)
                                                put("model", it.model)
                                                put("quantity", it.quantity)
                                                put("unitPrice", it.unitPrice)
                                                put("warrantyMonths", it.warrantyMonths)
                                            },
                                        )
                                    }
                                },
                            )
                        },
                    )
                }
            },
        )
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, root.toString())
            .apply()
    }

    private fun seedDefaults(
        products: MutableList<Product>,
        customers: MutableList<Customer>,
        orders: MutableList<Order>,
    ) {
        val now = System.currentTimeMillis()
        val p1 = Product("p_juki", "May may da Juki LU-1508N", "LU-1508N", 18500000L, 6, 12)
        val p2 = Product("p_fortuna", "May lang da Fortuna V50", "V50", 26500000L, 4, 12)
        val c1 = Customer("c_minhphat", "Xuong Giay Minh Phat", "0909123456", "KCN Tan Binh, TP.HCM", "Khach quen")
        val c2 = Customer("c_hoanganh", "Xuong Tui Xach Hoang Anh", "0918223344", "Binh Tan, TP.HCM", "")

        val handoverNearExpiry = now - (345L * 24L * 60L * 60L * 1000L)
        val sampleOrder = Order(
            id = "ord_01",
            orderCode = "VL-260115-108",
            customerId = c1.id,
            customerName = c1.name,
            customerPhone = c1.phone,
            items = listOf(OrderItem(p1.id, p1.name, p1.model, 1, p1.sellPrice, 12)),
            shippingFee = 300000L,
            depositAmount = 8800000L,
            notes = "Giao may tai xuong",
            createdAt = handoverNearExpiry,
            handoverTimeMillis = handoverNearExpiry,
        )

        products.clear()
        products.addAll(listOf(p1, p2))
        customers.clear()
        customers.addAll(listOf(c1, c2))
        orders.clear()
        orders.add(sampleOrder)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ViLuongTheme {
                ViLuongBusinessApp()
            }
        }
    }
}

@Composable
fun ViLuongTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = ZaloBlue,
            onPrimary = Color.White,
            secondary = ZaloCyan,
            background = Color(0xFFEEF6FF),
            surface = GlassSurface,
            onBackground = InkDark,
            onSurface = InkDark,
        ),
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = GlassSurface,
        border = BorderStroke(1.dp, GlassBorder),
        shadowElevation = 3.dp,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViLuongBusinessApp() {
    val context = LocalContext.current
    val products = remember { mutableStateListOf<Product>() }
    val customers = remember { mutableStateListOf<Customer>() }
    val orders = remember { mutableStateListOf<Order>() }
    val initialized = remember { mutableStateOf(false) }

    if (!initialized.value) {
        OfflineStore.loadOrSeed(context, products, customers, orders)
        initialized.value = true
    }

    var currentTab by remember { mutableStateOf(0) }
    var showDeletedOrders by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var editingOrder by remember { mutableStateOf<Order?>(null) }
    var showOrderForm by remember { mutableStateOf(false) }
    var orderToDelete by remember { mutableStateOf<Order?>(null) }
    var detailOrder by remember { mutableStateOf<Order?>(null) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }

    fun persistAll() {
        OfflineStore.save(context, products, customers, orders)
    }

    val activeOrders = orders.filter { !it.isDeleted }
    val deletedOrders = orders.filter { it.isDeleted }

    val expiringWarranties = activeOrders.flatMap { ord ->
        ord.items.mapNotNull { item ->
            val st = FormatUtils.calculateWarrantyStatus(ord.handoverTimeMillis, item.warrantyMonths)
            if (st.isExpiringSoon) Triple(ord, item, st) else null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFF2F8FF), Color(0xFFE2F0FF), Color(0xFFECF8FF)),
                ),
            ),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "VI LUONG BUSINESS",
                            color = ZaloBlue,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val updated = orders.map { it.copy(pendingSync = false) }
                                orders.clear()
                                orders.addAll(updated)
                                persistAll()
                                statusMessage = "Da dong bo toan bo du lieu Offline len may chu."
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Dong bo du lieu",
                                tint = ZaloBlue,
                            )
                        }
                        IconButton(
                            onClick = {
                                val exportDir = File(context.filesDir, "viluong_export").apply { mkdirs() }
                                val txtFile = File(exportDir, "don_hang.txt")
                                txtFile.writeText(
                                    activeOrders.joinToString("\n") {
                                        "${it.orderCode} | ${it.customerName} | ${FormatUtils.formatVnd(it.totalAmount)}"
                                    }.ifBlank { "Chua co don hang" },
                                )
                                val zipOut = File(context.cacheDir, "viluong_backup_${System.currentTimeMillis()}.zip")
                                val res = ZipUtils.createZipFromDirectory(exportDir, zipOut)
                                statusMessage = res.fold(
                                    onSuccess = { f -> "Da nen ZIP thanh cong: ${f.name}" },
                                    onFailure = { e -> e.message ?: "Loi nen ZIP" },
                                )
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Nen ZIP sao luu",
                                tint = ZaloBlue,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = GlassSurface),
                )
            },
            bottomBar = {
                NavigationBar(containerColor = GlassSurface) {
                    NavigationBarItem(
                        selected = currentTab == 0,
                        onClick = { currentTab = 0 },
                        icon = { Icon(imageVector = Icons.Default.Check, contentDescription = null) },
                        label = { Text(text = "Tong quan", fontSize = 11.sp) },
                    )
                    NavigationBarItem(
                        selected = currentTab == 1,
                        onClick = { currentTab = 1 },
                        icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                        label = { Text(text = "Don hang", fontSize = 11.sp) },
                    )
                    NavigationBarItem(
                        selected = currentTab == 2,
                        onClick = { currentTab = 2 },
                        icon = { Icon(imageVector = Icons.Default.Edit, contentDescription = null) },
                        label = { Text(text = "Khach hang", fontSize = 11.sp) },
                    )
                }
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (statusMessage != null) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = statusMessage ?: "",
                                    color = InkDark,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { statusMessage = null }) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Dong")
                                }
                            }
                        }
                    }
                }

                if (currentTab == 0) {
                    item {
                        OverviewTabContent(
                            activeOrders = activeOrders,
                            expiringWarranties = expiringWarranties,
                            onCreateOrderClick = {
                                editingOrder = null
                                showOrderForm = true
                            },
                            onOpenOrderClick = { ord -> detailOrder = ord },
                        )
                    }
                }

                if (currentTab == 1) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            editingOrder = null
                                            showOrderForm = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = "Tao don ban moi", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { showDeletedOrders = !showDeletedOrders },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text(
                                            text = if (showDeletedOrders) {
                                                "Don da ban (${activeOrders.size})"
                                            } else {
                                                "Da xoa (${deletedOrders.size})"
                                            },
                                            fontSize = 12.sp,
                                            color = ZaloBlue,
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Default.Search, contentDescription = null)
                                    },
                                    label = { Text(text = "Tim ma don, ten khach, ten may") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    val displayed = (if (showDeletedOrders) deletedOrders else activeOrders).filter { ord ->
                        val q = searchQuery.trim().lowercase()
                        q.isBlank() ||
                            ord.orderCode.lowercase().contains(q) ||
                            ord.customerName.lowercase().contains(q) ||
                            ord.items.any { it.machineName.lowercase().contains(q) }
                    }

                    items(displayed, key = { it.id }) { ord ->
                        OrderCardItem(
                            order = ord,
                            onOpenDetail = { detailOrder = ord },
                            onEdit = {
                                editingOrder = ord
                                showOrderForm = true
                            },
                            onDeleteRequest = { orderToDelete = ord },
                            onRestore = {
                                val idx = orders.indexOfFirst { it.id == ord.id }
                                if (idx >= 0) {
                                    orders[idx] = ord.copy(isDeleted = false, deletedAt = null, pendingSync = true)
                                    ord.items.forEach { item ->
                                        val pIdx = products.indexOfFirst { it.id == item.productId }
                                        if (pIdx >= 0) {
                                            val p = products[pIdx]
                                            products[pIdx] = p.copy(stockQty = (p.stockQty - item.quantity).coerceAtLeast(0))
                                        }
                                    }
                                    persistAll()
                                    statusMessage = "Da khoi phuc don ${ord.orderCode}."
                                }
                            },
                            onPermanentDelete = {
                                orders.removeAll { it.id == ord.id }
                                persistAll()
                                statusMessage = "Da xoa vinh vien don ${ord.orderCode}."
                            },
                        )
                    }
                }

                if (currentTab == 2) {
                    item {
                        Text(
                            text = "Nhan giu (long-press) vao khach hang de sua nhanh thong tin",
                            fontSize = 12.sp,
                            color = MutedText,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(customers, key = { it.id }) { cust ->
                        CustomerCardItem(
                            customer = cust,
                            orders = activeOrders.filter { it.customerId == cust.id },
                            onLongPress = { editingCustomer = cust },
                        )
                    }
                }
            }
        }
    }

    if (showOrderForm) {
        OrderFormDialog(
            initialOrder = editingOrder,
            products = products,
            customers = customers,
            onDismiss = {
                showOrderForm = false
                editingOrder = null
            },
            onSave = { savedOrder, previousOrder ->
                if (previousOrder != null) {
                    previousOrder.items.forEach { oldItem ->
                        val pIdx = products.indexOfFirst { it.id == oldItem.productId }
                        if (pIdx >= 0) {
                            products[pIdx] = products[pIdx].copy(
                                stockQty = products[pIdx].stockQty + oldItem.quantity,
                            )
                        }
                    }
                    val idx = orders.indexOfFirst { it.id == previousOrder.id }
                    if (idx >= 0) orders[idx] = savedOrder
                } else {
                    orders.add(0, savedOrder)
                }
                savedOrder.items.forEach { newItem ->
                    val pIdx = products.indexOfFirst { it.id == newItem.productId }
                    if (pIdx >= 0) {
                        products[pIdx] = products[pIdx].copy(
                            stockQty = (products[pIdx].stockQty - newItem.quantity).coerceAtLeast(0),
                        )
                    }
                }
                persistAll()
                showOrderForm = false
                editingOrder = null
                statusMessage = "Da luu don hang ${savedOrder.orderCode}."
            },
        )
    }

    orderToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { orderToDelete = null },
            title = { Text(text = "Xac nhan xoa don hang", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Xac nhan xoa don hang ${target.orderCode}? Don hang se duoc chuyen vao lich su da xoa va co the khoi phuc lai.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idx = orders.indexOfFirst { it.id == target.id }
                        if (idx >= 0) {
                            orders[idx] = target.copy(
                                isDeleted = true,
                                deletedAt = System.currentTimeMillis(),
                                pendingSync = true,
                            )
                            target.items.forEach { item ->
                                val pIdx = products.indexOfFirst { it.id == item.productId }
                                if (pIdx >= 0) {
                                    products[pIdx] = products[pIdx].copy(
                                        stockQty = products[pIdx].stockQty + item.quantity,
                                    )
                                }
                            }
                            persistAll()
                            if (detailOrder?.id == target.id) detailOrder = null
                            statusMessage = "Da chuyen don ${target.orderCode} vao lich su da xoa."
                        }
                        orderToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                ) {
                    Text(text = "Xac nhan xoa")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToDelete = null }) {
                    Text(text = "Huy")
                }
            },
        )
    }

    detailOrder?.let { ord ->
        OrderDetailDialog(
            order = ord,
            onDismiss = { detailOrder = null },
            onSyncFeedback = { msg -> statusMessage = msg },
        )
    }

    editingCustomer?.let { cust ->
        EditCustomerDialog(
            customer = cust,
            onDismiss = { editingCustomer = null },
            onSave = { updated ->
                val idx = customers.indexOfFirst { it.id == updated.id }
                if (idx >= 0) customers[idx] = updated
                for (i in orders.indices) {
                    if (orders[i].customerId == updated.id) {
                        orders[i] = orders[i].copy(
                            customerName = updated.name,
                            customerPhone = updated.phone,
                            pendingSync = true,
                        )
                    }
                }
                persistAll()
                editingCustomer = null
                statusMessage = "Da cap nhat khach hang ${updated.name}."
            },
        )
    }
}

@Composable
fun OverviewTabContent(
    activeOrders: List<Order>,
    expiringWarranties: List<Triple<Order, OrderItem, WarrantyStatusInfo>>,
    onCreateOrderClick: () -> Unit,
    onOpenOrderClick: (Order) -> Unit,
) {
    val totalRevenue = activeOrders.sumOf { it.totalAmount }
    val totalDebt = activeOrders.sumOf { it.remainingDebt }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Tong quan kinh doanh",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = InkDark,
                )
                Text(
                    text = "Doanh thu: ${FormatUtils.formatVnd(totalRevenue)}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = ZaloBlue,
                )
                Text(
                    text = "Cong no con lai: ${FormatUtils.formatVnd(totalDebt)} (${activeOrders.size} don)",
                    fontSize = 13.sp,
                    color = MutedText,
                )
                Button(
                    onClick = onCreateOrderClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Tao don ban may moi")
                }
            }
        }

        if (expiringWarranties.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WarningBg,
                border = BorderStroke(1.dp, WarningYellow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Canh bao bao hanh",
                            tint = WarningYellow,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Canh bao bao hanh duoi 30 ngay (${expiringWarranties.size} may)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF92400E),
                        )
                    }
                    expiringWarranties.forEach { (ord, item, status) ->
                        TextButton(
                            onClick = { onOpenOrderClick(ord) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${item.machineName} - ${ord.customerName}: con ${status.daysRemaining} ngay",
                                color = InkDark,
                                fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderCardItem(
    order: Order,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    onRestore: () -> Unit,
    onPermanentDelete: () -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = order.orderCode,
                    color = ZaloBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    text = FormatUtils.formatVnd(order.totalAmount),
                    color = InkDark,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
            }
            Text(
                text = "${order.customerName} - ${order.customerPhone}",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = InkDark,
            )
            order.items.forEach { item ->
                val w = FormatUtils.calculateWarrantyStatus(order.handoverTimeMillis, item.warrantyMonths)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!order.isDeleted && w.isExpiringSoon) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Canh bao bao hanh duoi 30 ngay",
                            tint = WarningYellow,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = "${item.machineName} x${item.quantity} (${FormatUtils.formatVnd(item.unitPrice)})",
                        fontSize = 12.sp,
                        color = MutedText,
                    )
                }
            }
            if (order.isDeleted) {
                Text(
                    text = "Da xoa luc: ${FormatUtils.formatDateTimeVN(order.deletedAt ?: order.createdAt)}",
                    fontSize = 12.sp,
                    color = DangerRed,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRestore,
                        colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "Khoi phuc", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onPermanentDelete,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "Xoa vinh vien", fontSize = 12.sp, color = DangerRed)
                    }
                }
            } else {
                Text(
                    text = "Con no: ${FormatUtils.formatVnd(order.remainingDebt)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (order.remainingDebt > 0L) WarningYellow else SuccessGreen,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenDetail,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "Chi tiet / Lich", fontSize = 11.sp, color = ZaloBlue)
                    }
                    OutlinedButton(
                        onClick = onEdit,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Sua don",
                            tint = ZaloBlue,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = onDeleteRequest,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Xoa don",
                            tint = DangerRed,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomerCardItem(
    customer: Customer,
    orders: List<Order>,
    onLongPress: () -> Unit,
) {
    val warranties = orders.flatMap { ord ->
        ord.items.map { item ->
            item to FormatUtils.calculateWarrantyStatus(ord.handoverTimeMillis, item.warrantyMonths)
        }
    }
    val hasExpiringSoon = warranties.any { it.second.isExpiringSoon }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress,
            ),
        shape = RoundedCornerShape(20.dp),
        color = GlassSurface,
        border = BorderStroke(1.dp, GlassBorder),
        shadowElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = customer.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = InkDark,
                )
                if (hasExpiringSoon) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Bao hanh sap het",
                        tint = WarningYellow,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(text = "SDT: ${customer.phone}", fontSize = 12.sp, color = MutedText)
            Text(text = "Dia chi: ${customer.address}", fontSize = 12.sp, color = MutedText)
            warranties.forEach { (item, st) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (st.isExpiringSoon) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = WarningYellow,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = "${item.machineName}: BH den ${FormatUtils.formatDateVN(st.expiryTimeMillis)} (con ${st.daysRemaining} ngay)",
                        fontSize = 12.sp,
                        color = if (st.isExpiringSoon) Color(0xFF92400E) else InkDark,
                    )
                }
            }
        }
    }
}

@Composable
fun OrderFormDialog(
    initialOrder: Order?,
    products: List<Product>,
    customers: List<Customer>,
    onDismiss: () -> Unit,
    onSave: (Order, Order?) -> Unit,
) {
    val firstCustomer = customers.firstOrNull()
    val firstProduct = products.firstOrNull()
    if (firstCustomer == null || firstProduct == null) return

    var selectedCustomerIdx by remember {
        mutableStateOf(
            customers.indexOfFirst { it.id == initialOrder?.customerId }.coerceAtLeast(0),
        )
    }
    var selectedProductIdx by remember {
        mutableStateOf(
            products.indexOfFirst { it.id == initialOrder?.items?.firstOrNull()?.productId }.coerceAtLeast(0),
        )
    }
    var quantityText by remember {
        mutableStateOf((initialOrder?.items?.firstOrNull()?.quantity ?: 1).toString())
    }
    var priceText by remember {
        mutableStateOf((initialOrder?.items?.firstOrNull()?.unitPrice ?: firstProduct.sellPrice).toString())
    }
    var shippingText by remember {
        mutableStateOf((initialOrder?.shippingFee ?: 0L).toString())
    }
    var depositText by remember {
        mutableStateOf((initialOrder?.depositAmount ?: 0L).toString())
    }
    var notesText by remember {
        mutableStateOf(initialOrder?.notes ?: "")
    }

    val chosenCustomer = customers[selectedCustomerIdx]
    val chosenProduct = products[selectedProductIdx]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialOrder != null) "Sua don hang ${initialOrder.orderCode}" else "Tao don ban may moi",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "1. Khach hang: ${chosenCustomer.name}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { selectedCustomerIdx = (selectedCustomerIdx + 1) % customers.size },
                    ) {
                        Text(text = "Doi khach", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val next = (selectedProductIdx + 1) % products.size
                            selectedProductIdx = next
                            priceText = products[next].sellPrice.toString()
                        },
                    ) {
                        Text(text = "Doi may", fontSize = 12.sp)
                    }
                }
                Text(text = "2. Danh sach may ban: ${chosenProduct.name}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { raw ->
                        quantityText = raw.filter { it.isDigit() }.take(4)
                    },
                    label = { Text(text = "So luong") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw ->
                        priceText = raw.filter { it.isDigit() }.take(12)
                    },
                    label = { Text(text = "Gia tien (VND)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shippingText,
                    onValueChange = { raw ->
                        shippingText = raw.filter { it.isDigit() }.take(10)
                    },
                    label = { Text(text = "Phi van chuyen (VND)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = depositText,
                    onValueChange = { raw ->
                        depositText = raw.filter { it.isDigit() }.take(12)
                    },
                    label = { Text(text = "Tien coc (VND)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text(text = "Ghi chu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    val qty = (quantityText.toIntOrNull() ?: 1).coerceAtLeast(1)
                    val unitPrice = (priceText.toLongOrNull() ?: chosenProduct.sellPrice).coerceAtLeast(0L)
                    val shipping = (shippingText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    val deposit = (depositText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    val item = OrderItem(
                        productId = chosenProduct.id,
                        machineName = chosenProduct.name,
                        model = chosenProduct.model,
                        quantity = qty,
                        unitPrice = unitPrice,
                        warrantyMonths = chosenProduct.warrantyMonths,
                    )
                    val saved = Order(
                        id = initialOrder?.id ?: "ord_$now",
                        orderCode = initialOrder?.orderCode ?: "VL-${(now / 1000L) % 100000L}",
                        customerId = chosenCustomer.id,
                        customerName = chosenCustomer.name,
                        customerPhone = chosenCustomer.phone,
                        items = listOf(item),
                        shippingFee = shipping,
                        depositAmount = deposit,
                        notes = notesText.trim(),
                        createdAt = initialOrder?.createdAt ?: now,
                        handoverTimeMillis = initialOrder?.handoverTimeMillis ?: now,
                        pendingSync = true,
                    )
                    onSave(saved, initialOrder)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
            ) {
                Text(text = "Luu don")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Huy")
            }
        },
    )
}

@Composable
fun OrderDetailDialog(
    order: Order,
    onDismiss: () -> Unit,
    onSyncFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val firstItem = order.items.firstOrNull()
    var localStatus by remember { mutableStateOf<String?>(null) }

    val handoverEvent = remember(order) {
        MachineScheduleEvent(
            orderId = order.orderCode,
            machineName = firstItem?.machineName ?: "May cong nghiep",
            customerName = "${order.customerName} (${order.customerPhone})",
            eventType = ScheduleType.HANDOVER,
            startTimeMillis = order.handoverTimeMillis,
            notes = order.notes,
        )
    }

    val warrantyMillis = remember(order, firstItem) {
        FormatUtils.calculateWarrantyExpiryMillis(
            order.handoverTimeMillis,
            firstItem?.warrantyMonths ?: 12,
        )
    }

    val warrantyEvent = remember(order, firstItem, warrantyMillis) {
        MachineScheduleEvent(
            orderId = order.orderCode,
            machineName = firstItem?.machineName ?: "May cong nghiep",
            customerName = "${order.customerName} (${order.customerPhone})",
            eventType = ScheduleType.WARRANTY,
            startTimeMillis = warrantyMillis,
            notes = "Bao hanh ${firstItem?.warrantyMonths ?: 12} thang. ${order.notes}".trim(),
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val ok = grants[Manifest.permission.READ_CALENDAR] == true &&
            grants[Manifest.permission.WRITE_CALENDAR] == true
        if (ok) {
            val r1 = CalendarSyncHelper.insertViaContentResolver(context, handoverEvent)
            val r2 = CalendarSyncHelper.insertViaContentResolver(context, warrantyEvent)
            localStatus = if (r1.isSuccess && r2.isSuccess) {
                "Da dong bo lich ban giao & bao hanh vao Google Lich."
            } else {
                r1.exceptionOrNull()?.message ?: r2.exceptionOrNull()?.message ?: "Loi ghi Google Lich."
            }
            onSyncFeedback(localStatus ?: "")
        } else {
            localStatus = "Chua cap quyen Lich. Hay dung nut Mo Google Lich."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Chi tiet ${order.orderCode}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Khach: ${order.customerName}", fontWeight = FontWeight.SemiBold)
                Text(text = "Tong tien: ${FormatUtils.formatVnd(order.totalAmount)}")
                Text(text = "Con no: ${FormatUtils.formatVnd(order.remainingDebt)}")
                firstItem?.let { item ->
                    val w = FormatUtils.calculateWarrantyStatus(order.handoverTimeMillis, item.warrantyMonths)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (w.isExpiringSoon) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Canh bao bao hanh",
                                tint = WarningYellow,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "Han BH: ${FormatUtils.formatDateVN(w.expiryTimeMillis)} (con ${w.daysRemaining} ngay)",
                            fontSize = 13.sp,
                            color = if (w.isExpiringSoon) Color(0xFF92400E) else InkDark,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                CalendarSyncButtons(
                    onIntentHandover = {
                        CalendarSyncHelper.launchCalendarIntent(context, handoverEvent)
                            .onSuccess { localStatus = "Da mo Google Lich cho lich ban giao." }
                            .onFailure { localStatus = it.message }
                    },
                    onIntentWarranty = {
                        CalendarSyncHelper.launchCalendarIntent(context, warrantyEvent)
                            .onSuccess { localStatus = "Da mo Google Lich cho lich bao hanh." }
                            .onFailure { localStatus = it.message }
                    },
                    onDirectContentResolverSync = {
                        if (CalendarSyncHelper.hasCalendarPermission(context)) {
                            val r1 = CalendarSyncHelper.insertViaContentResolver(context, handoverEvent)
                            val r2 = CalendarSyncHelper.insertViaContentResolver(context, warrantyEvent)
                            localStatus = if (r1.isSuccess && r2.isSuccess) {
                                "Da ghi truc tiep vao Google Lich."
                            } else {
                                r1.exceptionOrNull()?.message ?: r2.exceptionOrNull()?.message
                            }
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALENDAR,
                                    Manifest.permission.WRITE_CALENDAR,
                                ),
                            )
                        }
                    },
                )
                localStatus?.let { msg ->
                    Text(text = msg, fontSize = 12.sp, color = ZaloBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Dong")
            }
        },
    )
}

@Composable
fun CalendarSyncButtons(
    onIntentHandover: () -> Unit,
    onIntentWarranty: () -> Unit,
    onDirectContentResolverSync: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
            onClick = onIntentHandover,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
        ) {
            Icon(imageVector = Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Mo Google Lich: Ban giao may", fontSize = 12.sp)
        }
        OutlinedButton(
            onClick = onIntentWarranty,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "Mo Google Lich: Moc bao hanh", fontSize = 12.sp, color = ZaloBlue)
        }
        OutlinedButton(
            onClick = onDirectContentResolverSync,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "Ghi truc tiep qua ContentResolver", fontSize = 12.sp, color = InkDark)
        }
    }
}

@Composable
fun EditCustomerDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit,
) {
    var name by remember { mutableStateOf(customer.name) }
    var phone by remember { mutableStateOf(customer.phone) }
    var address by remember { mutableStateOf(customer.address) }
    var notes by remember { mutableStateOf(customer.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Sua thong tin khach hang", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(text = "Ten khach hang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(text = "So dien thoai") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(text = "Dia chi xuong") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(text = "Ghi chu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            customer.copy(
                                name = name.trim(),
                                phone = phone.trim(),
                                address = address.trim(),
                                notes = notes.trim(),
                            ),
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
            ) {
                Text(text = "Luu thay doi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Huy")
            }
        },
    )
}
