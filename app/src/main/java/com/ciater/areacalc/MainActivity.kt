package com.ciater.areacalc

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.ciater.areacalc.databinding.ActivityMainBinding
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var locationManager: LocationManager
    private val pointsList = ArrayList<GeoPointItem>(32)
    private val polygonOverlay = Polygon()
    private val mainHandler = Handler(Looper.getMainLooper())

    private enum class MapMode {
        AMOLED_DARK,
        HYBRID_SATELLITE
    }

    private var currentMapMode = MapMode.AMOLED_DARK
    private var hybridLabelsOverlay: TilesOverlay? = null

    private val esriSatelliteSource: OnlineTileSourceBase = object : XYTileSource(
        "EsriWorldImagery",
        0, 19, 256, ".jpg",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
        }
    }

    private val cartoDarkLabelsSource: OnlineTileSourceBase = object : XYTileSource(
        "CartoOnlyLabels",
        0, 19, 256, ".png",
        arrayOf("https://a.basemaps.cartocdn.com/dark_only_labels/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + ".png"
        }
    }

    private val locationPermissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchAveragedGpsLocation()
        } else {
            Toast.makeText(this, "Izin lokasi diperlukan untuk GPS langsung", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = packageName
        osmConfig.osmdroidTileCache = File(cacheDir, "osmdroid_tiles")
        osmConfig.cacheMapTileCount = 16

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        setupMap()
        setupButtons()
    }

    private fun setupMap() {
        val map = binding.mapView
        map.setMultiTouchControls(true)
        map.controller.setZoom(18.0)
        map.controller.setCenter(GeoPoint(-8.5069, 115.2625))

        polygonOverlay.fillPaint.color = ContextCompat.getColor(this, R.color.polygon_fill)
        polygonOverlay.outlinePaint.color = ContextCompat.getColor(this, R.color.pantone_mint_pastel)
        polygonOverlay.outlinePaint.strokeWidth = 4f
        map.overlays.add(polygonOverlay)

        val mapEventsReceiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                addPoint(p.latitude, p.longitude, "MAP")
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        }
        map.overlays.add(MapEventsOverlay(mapEventsReceiver))

        applyMapMode(MapMode.AMOLED_DARK)
    }

    private fun applyMapMode(mode: MapMode) {
        val map = binding.mapView
        currentMapMode = mode

        hybridLabelsOverlay?.let {
            map.overlays.remove(it)
            it.onDetach(map)
            hybridLabelsOverlay = null
        }

        when (mode) {
            MapMode.AMOLED_DARK -> {
                map.setTileSource(TileSourceFactory.MAPNIK)
                map.overlayManager.tilesOverlay.setColorFilter(TilesOverlay.INVERT_COLORS)
                binding.btnMapMode.text = "Mode: AMOLED"
            }
            MapMode.HYBRID_SATELLITE -> {
                map.overlayManager.tilesOverlay.setColorFilter(null)
                map.setTileSource(esriSatelliteSource)

                val labelProvider = MapTileProviderBasic(applicationContext, cartoDarkLabelsSource)
                val labelOverlay = TilesOverlay(labelProvider, applicationContext).apply {
                    loadingBackgroundColor = Color.TRANSPARENT
                    loadingLineColor = Color.TRANSPARENT
                }
                hybridLabelsOverlay = labelOverlay
                map.overlays.add(0, labelOverlay)
                binding.btnMapMode.text = "Mode: Hybrid"
            }
        }
        map.invalidate()
    }

    private fun setupButtons() {
        binding.btnMapMode.setOnClickListener {
            val options = arrayOf(
                "AMOLED Dark Vector (Hemat Baterai & RAM)",
                "Hybrid View (Citra Satelit + Label Jalan)"
            )
            val checkedIndex = if (currentMapMode == MapMode.AMOLED_DARK) 0 else 1

            AlertDialog.Builder(this)
                .setTitle("Pilih Tampilan Peta")
                .setSingleChoiceItems(options, checkedIndex) { dialog, which ->
                    if (which == 0) {
                        applyMapMode(MapMode.AMOLED_DARK)
                    } else {
                        applyMapMode(MapMode.HYBRID_SATELLITE)
                    }
                    dialog.dismiss()
                }
                .show()
        }

        binding.btnAddGps.setOnClickListener {
            checkPermissionAndFetchGps()
        }

        binding.btnAddPin.setOnClickListener {
            val center = binding.mapView.mapCenter
            addPoint(center.latitude, center.longitude, "MAP")
        }

        binding.btnUndo.setOnClickListener {
            if (pointsList.isNotEmpty()) {
                pointsList.removeAt(pointsList.lastIndex)
                redrawMapAndCalculate()
            }
        }

        binding.btnClear.setOnClickListener {
            pointsList.clear()
            redrawMapAndCalculate()
        }

        binding.btnSaveArea.setOnClickListener {
            showSaveDialog()
        }

        binding.btnLoadArea.setOnClickListener {
            showSavedAreasDialog()
        }
    }

    private fun showSaveDialog() {
        if (pointsList.isEmpty()) {
            Toast.makeText(this, "Belum ada titik koordinat untuk disimpan", Toast.LENGTH_SHORT).show()
            return
        }

        val input = EditText(this).apply {
            hint = "Nama lokasi / proyek (mis. Lahan Ubud)"
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            setHintTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
        }

        AlertDialog.Builder(this)
            .setTitle("Simpan Daftar Koordinat")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                val name = input.text.toString().trim()
                val areaSqM = AreaMath.calculatePolygonAreaSqMeters(pointsList)
                val savedFile = AreaStorage.saveArea(this, name, areaSqM, pointsList)
                Toast.makeText(this, "Tersimpan: ${savedFile.name}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showSavedAreasDialog() {
        val records = AreaStorage.listSavedAreas(this)
        if (records.isEmpty()) {
            Toast.makeText(this, "Belum ada data area tersimpan", Toast.LENGTH_SHORT).show()
            return
        }

        val labels = records.map { rec ->
            String.format(
                Locale.US,
                "%s\n%.2f m² (%d titik) • %s",
                rec.title,
                rec.areaSqM,
                rec.points.size,
                rec.timestamp
            )
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Daftar Koordinat Tersimpan")
            .setItems(labels) { _, index ->
                showRecordActionDialog(records[index])
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showRecordActionDialog(record: SavedAreaRecord) {
        val actions = arrayOf(
            "Muat ke Peta",
            "Salin Koordinat (Format CSV)",
            "Hapus Data Ini"
        )

        AlertDialog.Builder(this)
            .setTitle(record.title)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> {
                        pointsList.clear()
                        pointsList.addAll(record.points)
                        redrawMapAndCalculate()
                        record.points.firstOrNull()?.let { first ->
                            binding.mapView.controller.animateTo(GeoPoint(first.latitude, first.longitude))
                        }
                        Toast.makeText(this, "Area '${record.title}' dimuat", Toast.LENGTH_SHORT).show()
                    }
                    1 -> {
                        val csvText = AreaStorage.formatAsCsv(record)
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("AreaCSV", csvText))
                        Toast.makeText(this, "CSV disalin ke clipboard", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        AreaStorage.deleteArea(this, record.fileName)
                        Toast.makeText(this, "Data dihapus", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun checkPermissionAndFetchGps() {
        val hasFine = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine) {
            fetchAveragedGpsLocation()
        } else {
            locationPermissionRequest.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    /**
     * Multi-Sample GPS Averaging: mengumpulkan hingga 4 sampel selama maks 3 detik,
     * menghitung rata-rata tertimbang berdasarkan akurasi satelit, lalu mematikan GPS.
     */
    @SuppressLint("MissingPermission")
    private fun fetchAveragedGpsLocation() {
        binding.tvStatus.text = "Mengunci & merata-rata sinyal GPS (maks 3 dtk)..."
        binding.btnAddGps.isEnabled = false

        val samples = ArrayList<Location>(4)
        var finished = false
        lateinit var listener: LocationListener

        fun finalizeSamples() {
            if (finished) return
            finished = true
            locationManager.removeUpdates(listener)
            binding.btnAddGps.isEnabled = true

            if (samples.isEmpty()) {
                binding.tvStatus.text = "Sinyal GPS belum terkunci, coba lagi"
                return
            }

            var weightSum = 0.0
            var weightedLat = 0.0
            var weightedLon = 0.0
            var bestAcc = Float.MAX_VALUE

            for (loc in samples) {
                val acc = loc.accuracy.coerceAtLeast(1.0f)
                if (acc < bestAcc) bestAcc = acc
                val w = 1.0 / (acc * acc)
                weightSum += w
                weightedLat += loc.latitude * w
                weightedLon += loc.longitude * w
            }

            val finalLat = weightedLat / weightSum
            val finalLon = weightedLon / weightSum

            binding.mapView.controller.animateTo(GeoPoint(finalLat, finalLon))
            addPoint(finalLat, finalLon, "GPS[${samples.size}x] ±${bestAcc.toInt()}m")
        }

        val timeoutRunnable = Runnable { finalizeSamples() }

        listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                samples.add(location)
                binding.tvStatus.text = "Sampel GPS: ${samples.size}/4 (±${location.accuracy.toInt()}m)..."
                if (samples.size >= 4) {
                    mainHandler.removeCallbacks(timeoutRunnable)
                    finalizeSamples()
                }
            }

            override fun onProviderDisabled(provider: String) {
                mainHandler.removeCallbacks(timeoutRunnable)
                finished = true
                locationManager.removeUpdates(this)
                binding.btnAddGps.isEnabled = true
                Toast.makeText(this@MainActivity, "Aktifkan GPS perangkat", Toast.LENGTH_SHORT).show()
            }
        }

        try {
            val provider = if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                LocationManager.GPS_PROVIDER
            } else {
                LocationManager.NETWORK_PROVIDER
            }
            locationManager.requestLocationUpdates(provider, 300L, 0f, listener)
            mainHandler.postDelayed(timeoutRunnable, 3000L)
        } catch (e: Exception) {
            binding.btnAddGps.isEnabled = true
            binding.tvStatus.text = "Gagal mengakses GPS: ${e.message}"
        }
    }

    private fun addPoint(lat: Double, lon: Double, source: String) {
        pointsList.add(GeoPointItem(lat, lon, source))
        redrawMapAndCalculate()
    }

    /**
     * Membuat badge teks kecil untuk menampilkan panjang sisi (meter) di tengah garis poligon.
     */
    private fun createEdgeDistanceBadge(text: String): BitmapDrawable {
        val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFBE98") // Pantone Peach Fuzz
            textSize = 28f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val paintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CC000000")
            style = Paint.Style.FILL
        }

        val textWidth = paintText.measureText(text)
        val padX = 14f
        val padY = 8f
        val width = (textWidth + padX * 2).toInt().coerceAtLeast(1)
        val height = (34f + padY * 2).toInt()

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 8f, 8f, paintBg)
        canvas.drawText(text, width * 0.5f, height * 0.5f + 10f, paintText)

        return BitmapDrawable(resources, bmp)
    }

    private fun redrawMapAndCalculate() {
        val map = binding.mapView
        map.overlays.removeAll { it is Marker }

        val geoPoints = ArrayList<GeoPoint>(pointsList.size)

        pointsList.forEachIndexed { index, item ->
            val gp = GeoPoint(item.latitude, item.longitude)
            geoPoints.add(gp)

            val marker = Marker(map)
            marker.position = gp
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            marker.title = "Titik #${index + 1} (${item.source})"
            marker.snippet = String.format(Locale.US, "%.6f, %.6f (Tahan & geser untuk koreksi)", item.latitude, item.longitude)

            // Aktifkan drag-and-drop pin untuk koreksi presisi batas lahan
            marker.isDraggable = true
            marker.setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                override fun onMarkerDrag(m: Marker) {}
                override fun onMarkerDragStart(m: Marker) {}
                override fun onMarkerDragEnd(m: Marker) {
                    val pos = m.position
                    pointsList[index] = GeoPointItem(pos.latitude, pos.longitude, "DRAG")
                    redrawMapAndCalculate()
                }
            })

            map.overlays.add(marker)
        }

        // Gambar label panjang setiap sisi di titik tengah garis
        val count = pointsList.size
        if (count >= 2) {
            val edgeCount = if (count == 2) 1 else count
            for (i in 0 until edgeCount) {
                val p1 = pointsList[i]
                val p2 = pointsList[(i + 1) % count]
                val dist = AreaMath.distanceMeters(p1.latitude, p1.longitude, p2.latitude, p2.longitude)

                val midLat = (p1.latitude + p2.latitude) * 0.5
                val midLon = (p1.longitude + p2.longitude) * 0.5

                val labelMarker = Marker(map)
                labelMarker.position = GeoPoint(midLat, midLon)
                labelMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                labelMarker.icon = createEdgeDistanceBadge(String.format(Locale.US, "%.1fm", dist))
                labelMarker.setInfoWindow(null)
                map.overlays.add(labelMarker)
            }
        }

        polygonOverlay.points = geoPoints
        map.invalidate()

        val areaSqM = AreaMath.calculatePolygonAreaSqMeters(pointsList)
        val areaHa = areaSqM / 10000.0
        val areaAre = areaSqM / 100.0
        val perimeterM = AreaMath.calculatePerimeterMeters(pointsList)

        binding.tvAreaResult.text = String.format(
            Locale.US,
            "Luas: %.2f m² (%.4f ha)",
            areaSqM,
            areaHa
        )

        binding.tvPerimeterResult.text = String.format(
            Locale.US,
            "Keliling: %.2f m | %.2f are",
            perimeterM,
            areaAre
        )

        val lastInfo = pointsList.lastOrNull()?.let {
            String.format(Locale.US, " | Terakhir: %.5f, %.5f [%s]", it.latitude, it.longitude, it.source)
        } ?: ""

        binding.tvStatus.text = "Titik: ${pointsList.size}$lastInfo"
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        hybridLabelsOverlay?.onDetach(binding.mapView)
        binding.mapView.onDetach()
        super.onDestroy()
    }
}
