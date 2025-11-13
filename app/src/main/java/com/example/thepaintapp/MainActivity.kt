package com.example.thepaintapp

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.applyCanvas
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.thepaintapp.ui.theme.ThePaintAppTheme
import kotlinx.coroutines.launch
import java.io.OutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ThePaintAppTheme {
                ThePaintAppTheme {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = "welcome") {
                        composable("welcome") { WelcomeScreen(navController) }
                        composable("instructions") { InstructionsScreen(navController) }
                        composable("paint") { PaintApp() }
                    }
                }
            }
        }
    }
}
// Pantalla de inicio
@Composable
fun WelcomeScreen(navController: NavController) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Bienvenido a ThePaintApp", fontSize = 24.sp)
        Spacer(modifier = Modifier.size(16.dp))
        Button(onClick = { navController.navigate("instructions") }) {
            Text("Ver instrucciones")
        }
        Spacer(modifier = Modifier.size(16.dp))
        Button(onClick = { navController.navigate("paint") }) {
            Text("Empezar a dibujar")
        }
    }
}

// Pantalla de instrucciones
@Composable
fun InstructionsScreen(navController: NavController) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        Text("Instrucciones de uso", fontSize = 20.sp)
        Spacer(modifier = Modifier.size(8.dp))
        Text("""
            1. Selecciona un color en la parte superior.
            2. Ajusta el tamaño del pincel.
            3. Usa el botón Eraser para borrar.
            4. Pulsa Reset para limpiar el lienzo.
            5. Pulsa Save para guardar tu dibujo en la galería.
        """.trimIndent())
        Spacer(modifier = Modifier.size(16.dp))
        Button(onClick = { navController.navigate("paint") }) {
            Text("Ir a dibujar")
        }
    }
}

@Composable
fun ColorPicker(onColorSelected: (Color) -> Unit) {
    val context = LocalContext.current.applicationContext
    val colorMap = mapOf(Color.Red to "Red",
        Color.Green to "Green",
        Color.Blue to "Blue",
        Color.Black to "Black"
    )
    Row {
        colorMap.forEach { (color, name) ->
            Box(Modifier.size(40.dp)
                .background(color, CircleShape)
                .padding(4.dp)
                .clickable{
                   onColorSelected(color)
                    Toast.makeText(context, name, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}
@Composable
fun BrushSizeSelector(currentSize: Float, onSizeSelected: (Float) -> Unit,
                      isEraser: Boolean, keepMode: (Boolean) -> Unit) {
    var sizeText by remember { mutableStateOf(currentSize.toString()) }

    Row {
        BasicTextField(
            value = sizeText,
            onValueChange = {
                sizeText = it
                val newSize = it.toFloatOrNull() ?: currentSize
                onSizeSelected(newSize)
                keepMode(isEraser)
            },
            textStyle = TextStyle(fontSize = 16.sp),
            modifier = Modifier.width(60.dp)
                .background(Color.LightGray, CircleShape)
                .padding(8.dp)
        )
        Text("px", Modifier.align(Alignment.CenterVertically))
    }
}

data class Line(val start: Offset,
    val end: Offset,
    val color: Color,
    val strokeWidth: Float = 10f)

suspend fun saveDrawingToGallery(context: Context, lines: List<Line>) {
    val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
    bitmap.applyCanvas {
        drawColor(android.graphics.Color.WHITE)
        lines.forEach{ line ->
            val paint = android.graphics.Paint().apply {
                color = line.color.toArgb()
                strokeWidth = line.strokeWidth
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND

            }
            drawLine(line.start.x, line.start.y, line.end.x, line.end.y, paint)
        }
    }
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "drawing_${System.currentTimeMillis()}.png")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/ThePaintApp")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

    if (uri != null) {
        val outputStream: OutputStream? = resolver.openOutputStream(uri)
        outputStream.use {
            if (it != null) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)

            }
        }
        Toast.makeText(context, "Saved to gallery", Toast.LENGTH_SHORT).show()
    } else {
        Toast.makeText(context, "Failed to Save", Toast.LENGTH_SHORT).show()
    }
}


@Composable
fun PaintApp() {
    val context = LocalContext.current
    val  coroutine = rememberCoroutineScope()

    var currentColor by remember { mutableStateOf(Color.Black) }
    val lines = remember { mutableStateListOf<Line>() }
    var brushSize by remember { mutableStateOf(10f) }
    var isEraser by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, "Require Permission", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            launcher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
    Column (Modifier.fillMaxSize()) {
        Row (
            Modifier.fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ){
            ColorPicker { selectedColor ->
                currentColor = selectedColor
                isEraser = false
            }
            BrushSizeSelector(brushSize, onSizeSelected = { selectedSize -> brushSize = selectedSize},
                isEraser = isEraser, keepMode = { keepEraserMode -> isEraser = keepEraserMode })
            Button(onClick = {isEraser = true}) {
                Text("Eraser")
            }
            Button(onClick = {lines.clear()}) {
                Text("Reset")
            }
            Button(onClick = {
                coroutine.launch {
                    saveDrawingToGallery(context, lines)
                }
            }) {
                Text("Save")
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()
            .background(Color.White)
            .pointerInput(true) {
                detectDragGestures { change, dragAmount ->
                    change.consume()

                    val line = Line(
                        start = change.position - dragAmount,
                        end = change.position,
                        color = if (isEraser) Color.White else currentColor,
                        strokeWidth = brushSize
                    )
                    lines.add(line)
                }
            }) {
            lines.forEach { line ->
                drawLine(
                    color = line.color,
                    start = line.start,
                    end = line.end,
                    strokeWidth = line.strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}