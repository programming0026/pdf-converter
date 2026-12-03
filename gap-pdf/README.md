# gap-pdf · PDF Studio para Android

App Android de herramientas PDF **100 % offline** (nombre en pantalla: **PDF Studio**). Toma la lógica del servicio REST [`sbj-pdf`](../sbj-pdf/README.md) y la ejecuta en el dispositivo, sin servidor ni conexión a internet. El tema visual (indigo/cyan, tarjetas por categoría, modo oscuro) viene de la web [`react-pdf`](../react-pdf/README.md). La interfaz y los mensajes de error están en español.

## Funcionalidades

| P | Herramienta |
|---|---|
| P0 | Abrir / visualizar / compartir PDF (también "Abrir con…"), Combinar, Dividir (por páginas o por tamaño), Extraer páginas, Rotar, Imágenes → PDF, PDF → imágenes |
| P1 | Extraer texto, Comprimir, Marca de agua, Proteger / Quitar contraseña |
| P2 | OCR sin conexión, PDF → DOCX, PDF → Markdown |

## Stack

| Pieza | Uso |
|---|---|
| Kotlin 2.1 · JVM 21 · Gradle 8.11 (AGP 8.7) | Lenguaje y build |
| Android `minSdk 26` / `targetSdk 35` | Plataforma |
| Jetpack Compose + Material 3 + Navigation | UI |
| PdfBox-Android 2.0.27 | Combinar, dividir, rotar, texto, marcas de agua, cifrado, compresión |
| `android.graphics.pdf.PdfRenderer` | Visor y PDF → imágenes (render nativo, rápido) |
| Tesseract4Android | OCR offline (`spa` y `eng` incluidos en `pdf-engine/src/main/assets/tessdata`, variante *fast*) |
| Google AdMob + UMP | Banner adaptativo + intersticial con frecuencia limitada y consentimiento GDPR |

## Módulos

- **`pdf-engine`**: biblioteca sin UI, equivalente a los servicios de `sbj-pdf`.
- **`app`**: UI Compose. Cada herramienta es un `ToolSpec` declarativo en `tools/ToolCatalog.kt` (igual que `tools.js` en `react-pdf`); la pantalla genérica dibuja el formulario. **Añadir una herramienta = añadir un `ToolSpec`.**

```
pdf-engine/src/main/kotlin/com/juniverse/gap/pdf/
├── PdfEditService.kt          # rotar, extraer páginas, combinar, dividir, marca de agua
├── PdfTextService.kt          # extraer texto y contar páginas
├── PdfConversionService.kt    # imágenes ↔ PDF (con orientación EXIF)
├── PdfOptimizeService.kt      # comprimir
├── PdfSecurityService.kt      # proteger / quitar contraseña
├── PdfPageRenderer.kt         # render nativo de páginas
├── PdfFiles.kt                # apertura central de documentos (valida y gestiona contraseña)
├── PdfValidator.kt            # validaciones de entrada (equivale a ValidatorUtil de sbj-pdf)
├── PageSelection.kt           # selección de páginas "1-3, 5, 8-10"
├── ZipService.kt
├── convert/                   # PDF → Markdown / DOCX / texto con OCR
├── ocr/OcrEngine.kt           # Tesseract
├── text/                      # estructura del documento, escritores Markdown y DOCX
└── model/                     # modelos, OcrLanguage, InvalidInputException…

app/src/main/kotlin/com/juniverse/gap/
├── MainActivity.kt · GapApplication.kt
├── tools/                     # ToolSpec, ToolCatalog, PdfEngines
├── data/                      # FileStore (SAF), Settings (tema)
├── ads/                       # AdMob + consentimiento
└── ui/                        # home, tool, viewer, theme, components
```

## Validaciones y errores

Todas las entradas inválidas se reportan como `InvalidInputException` (hereda de `IllegalArgumentException`), y la pantalla muestra su mensaje en español.

- **El archivo es de verdad un PDF o una imagen**: `PdfValidator.validatePdf` busca la firma `%PDF-` en los primeros 1024 bytes y `validateImageFile` decodifica solo las dimensiones; no se confía en la extensión. Se comprueba al importar cada archivo y de nuevo al abrir el PDF en el motor.
- **Parámetros**: rango de páginas dentro del documento, DPI entre 72 y 600, tamaño y páginas por archivo ≥ 1, ángulo múltiplo de 90°, contraseña y texto de marca de agua no vacíos, al menos dos PDF para combinar.
- **PDF cifrado**: `PasswordRequiredException` pide la contraseña al importarlo.

## Idiomas del OCR

`OcrLanguage` es el enum de idiomas admitidos (`SPANISH` → `spa`, `ENGLISH` → `eng`), igual que en la API. `OcrLanguage.toTesseractCode(...)` los une al formato de Tesseract (`spa+eng`). Para añadir un idioma: una constante nueva en el enum y su `*.traineddata` en `pdf-engine/src/main/assets/tessdata`.

## Compilar (todo en Docker)

```sh
./build.sh                      # tests del motor + APK debug  → app/build/outputs/apk/debug/app-debug.apk
./build.sh :app:bundleRelease   # AAB de release
./build.sh :pdf-engine:testDebugUnitTest   # solo los tests del motor
```

No necesitas JDK, Gradle ni Android SDK en el host: el `Dockerfile` los trae. La caché de Gradle vive en el volumen `gap-gradle-cache`.

- Gradle avisa de que `sdk.dir` de `local.properties` no existe; es el SDK de Android Studio en Windows y dentro del contenedor se usa el del `Dockerfile`, así que no afecta.
- Si compilaste antes desde Android Studio y Docker falla en `:app:packageDebugResources`, ejecuta `./build.sh :app:clean` y vuelve a compilar.

## AdMob

Por defecto se usan los **IDs de prueba** de Google (debug siempre los usa). Para publicar, pasa los reales como propiedades de Gradle (no los subas al repo). Con Docker van en la línea de comandos, porque el contenedor no lee el `~/.gradle/gradle.properties` del equipo:

```sh
./build.sh :app:bundleRelease -Pgap.admob.appId=ca-app-pub-XXXX~YYYY \
  -Pgap.admob.bannerId=ca-app-pub-XXXX/ZZZZ -Pgap.admob.interstitialId=ca-app-pub-XXXX/WWWW
```

Cómo crear los IDs, firmar el AAB y subirlo a Play: [`docs/PUBLICAR.md`](docs/PUBLICAR.md). Política de privacidad: [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md).

## Notas de diseño

- Los archivos se leen y escriben con el selector del sistema (SAF): no se piden permisos de almacenamiento.
- PDF cifrado: se pide la contraseña al importarlo y se trabaja sobre una copia descifrada en caché (se borra al arrancar la app).
- Mejoras respecto a `sbj-pdf`: marca de agua centrada en cada página, rotación solo en múltiplos de 90°, compresión que reescala y no sustituye imágenes si no ganan tamaño, selección de páginas flexible (`1-3, 5, 8-10`) y varias imágenes → PDF con orientación EXIF.
- PDF → DOCX es nativo (OOXML generado sin dependencias) y comparte con Markdown la detección de títulos y listas.
- El código y los comentarios (KDoc) están en inglés; los textos que ve el usuario, en español.
