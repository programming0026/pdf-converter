# sbj-pdf · API de PDF Studio

API REST en **Spring Boot 4 / Java 21** que procesa archivos PDF con [Apache PDFBox](https://pdfbox.apache.org). Es el backend de [PDF Studio](../README.md) y lo consume el frontend [`react-pdf`](../react-pdf/README.md).

![Swagger UI](../docs/screenshots/swagger.png)

## Stack

- Java 21, Spring Boot 4.0.1 (`spring-boot-starter-webmvc`)
- Apache PDFBox 3.0.5 (+ `pdfbox-tools` 3.0.5)
- Tess4J 5.13.0 (OCR con Tesseract)
- Bean Validation (`spring-boot-starter-validation`) y Actuator (health)
- springdoc-openapi 3.0.3 (Swagger UI)
- Lombok
- Maven

## Requisitos

- JDK 21 y Maven 3.9+ (o solo Docker)

## Ejecución

### Maven

```bash
mvn spring-boot:run
# o
mvn clean package && java -jar target/sbj-pdf-1.0.2.jar
```

### Docker

```bash
docker build -t pdf-studio-backend .
docker run -p 9097:9097 pdf-studio-backend
```

O con todo el proyecto desde la raíz: `docker compose up -d --build`.

El `Dockerfile` compila con `maven:3.9.7-amazoncorretto-21-al2023` y ejecuta el JAR sobre `eclipse-temurin:21-jre-noble` con Tesseract (`spa` y `eng`) instalado, mediante `run.sh` (zona horaria `America/Mexico_City`; se pueden pasar opciones JVM con `JAVA_OPTS`).

| Recurso | URL |
|---|---|
| API | http://localhost:9097/api/pdf |
| Swagger UI | http://localhost:9097/api/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:9097/api/v3/api-docs |
| Health | http://localhost:9097/api/management/health |

## Configuración (`application.properties`)

| Propiedad | Valor |
|---|---|
| `server.port` | `9097` |
| `spring.application.name` | `sbj-pdf` |
| `spring.servlet.multipart.max-file-size` | `100MB` |
| `spring.servlet.multipart.max-request-size` | `100MB` |

### CORS

Solo los orígenes de `cors.allowed-origins` pueden llamar a la API desde un navegador (por defecto `http://localhost:5173` y `http://localhost:3003`; se sobrescribe con la variable `CORS_ALLOWED_ORIGINS`, separando varios con coma). Se permiten `POST` y `OPTIONS`, y se exponen los headers `Content-Disposition`, `X-Trace-Id` y `Retry-After` para que el frontend los lea. Si un gateway delante ya añade cabeceras CORS, desactívalas allí o aquí para que no se dupliquen.

### Rate limiting

Cada cliente tiene un *token bucket* en memoria (por instancia) sobre `/api/pdf/**`; health, Swagger y los preflight `OPTIONS` no se limitan. Al agotarlo responde `429` con `Retry-After` y el mismo formato `problem+json` que los demás errores.

| Propiedad | Variable | Valor por defecto |
|---|---|---|
| `ratelimit.enabled` | `RATELIMIT_ENABLED` | `true` |
| `ratelimit.requests-per-minute` | `RATELIMIT_REQUESTS_PER_MINUTE` | `60` |
| `ratelimit.burst` | `RATELIMIT_BURST` | `20` |
| `ratelimit.trust-forwarded-header` | `RATELIMIT_TRUST_FORWARDED_HEADER` | `false` |

### Operaciones pesadas

Render a imagen, conversión a Markdown (OCR), compresión, división y marca de agua mantienen documentos completos en memoria, así que solo `heavywork.max-concurrent` pueden ejecutarse a la vez (por instancia). Una petición espera hasta `heavywork.queue-timeout-seconds` por un cupo; si no se libera responde `503` con `Retry-After` y `problem+json`.

`pdf-to-image` y `pdf-to-markdown` rechazan con `400` los PDF de más de `heavywork.max-pages` páginas. `pdf-to-image` y `split` escriben el ZIP página por página (en streaming), por lo que solo una página o documento está en memoria a la vez.

| Propiedad | Variable | Valor por defecto |
|---|---|---|
| `heavywork.enabled` | `HEAVYWORK_ENABLED` | `true` |
| `heavywork.max-concurrent` | `HEAVYWORK_MAX_CONCURRENT` | `2` |
| `heavywork.queue-timeout-seconds` | `HEAVYWORK_QUEUE_TIMEOUT_SECONDS` | `10` |
| `heavywork.max-pages` | `HEAVYWORK_MAX_PAGES` | `500` |

El heap de la JVM se limita con `-XX:MaxRAMPercentage` (`MAX_RAM_PERCENTAGE`, por defecto `50`, porque Tesseract y el renderizado de PDFBox usan memoria fuera del heap), de modo que respete el límite de memoria del contenedor; un valor en `JAVA_OPTS` tiene prioridad.

### Conversión a Markdown en segundo plano

El OCR de un documento largo puede tardar muchos minutos, así que `/converter/pdf-to-markdown/jobs` lo ejecuta fuera de la petición: el PDF se guarda en un archivo temporal, un único trabajador convierte los trabajos de uno en uno (el OCR consume mucha memoria) y el resultado también se guarda en un archivo temporal, no en memoria. En memoria solo queda el estado de cada trabajo. Los PDF dañados, con contraseña o con más de `heavywork.max-pages` páginas se rechazan con `400` al subirlos.

| Propiedad | Variable | Por defecto |
|---|---|---|
| `markdownjob.max-queued` | `MARKDOWNJOB_MAX_QUEUED` | `5` (trabajos en espera; si se supera, `503`) |
| `markdownjob.ttl-minutes` | `MARKDOWNJOB_TTL_MINUTES` | `30` (minutos que se conserva un trabajo terminado) |

Los trabajos terminados se borran al descargar el resultado, al cancelarlos o al caducar. Al apagar la aplicación se borran todos, y al arrancar se eliminan los archivos temporales `pdfjob-*` que haya dejado una caída anterior. Los trabajos viven en memoria del proceso: un reinicio los pierde y no se comparten entre instancias.

## Endpoints

Base: `/api/pdf` · Todos son `POST` con `multipart/form-data`.

| Endpoint | Parámetros | Respuesta |
|---|---|---|
| `/extract/text` | `file` | JSON `ResponseDTO<String>` |
| `/extract/text/pages` | `file`, `start`, `end` | JSON `ResponseDTO<String>` |
| `/rotate` | `file`, `angle` | PDF `*_rotate.pdf` |
| `/rotate/pages` | `file`, `angle`, `start`, `end` | PDF `*_rotate.pdf` |
| `/extract/document/pages` | `file`, `start`, `end` | PDF `*_extract.pdf` |
| `/converter/image-to-pdf` | `file` (imagen) | PDF `*_converter.pdf` |
| `/converter/pdf-to-image` | `file`, `dpi` (def. `300`) | ZIP `*_images.zip` |
| `/merge/document` | `files` (varios PDF) | PDF `files_merge.pdf` |
| `/split/document` | `file`, `sizePerDocument` en bytes (def. `1048576`) | ZIP `*_split.zip` |
| `/compress/document` | `file` | PDF `*_compress.pdf` |
| `/remove` | `file`, `password` (**Base64**) | PDF `*_rm_pwd.pdf` |
| `/watermark` | `file`, `angle`, `watermark` (texto) | PDF `*_watermark.pdf` |
| `/converter/pdf-to-markdown` | `file`, `pageSeparators` (def. `false`), `removePageNumbers` (def. `true`), `ocr` (opcional), `lang` (opcional, repetible) | Markdown `*.md` |

Conversión en segundo plano (mismos parámetros que `/converter/pdf-to-markdown`):

| Endpoint | Descripción |
|---|---|
| `POST /converter/pdf-to-markdown/jobs` | Encola la conversión; responde `202` con `{"jobId": "…"}` |
| `GET /converter/pdf-to-markdown/jobs/{id}` | Estado: `{id, status, processedPages, totalPages, error}`, con `status` = `QUEUED`, `RUNNING`, `DONE` o `FAILED` |
| `GET /converter/pdf-to-markdown/jobs/{id}/result` | Descarga el Markdown (con `X-Page-Count` y `X-Ocr-Pages`) y borra el trabajo; `409` si no ha terminado |
| `DELETE /converter/pdf-to-markdown/jobs/{id}` | Cancela el trabajo o descarta su resultado |

Un `id` desconocido o caducado responde `404`. El front consulta el estado cada 3 segundos, lo que cabe en el límite de `ratelimit`.

`angle` es el enum `Angles`: `DEGREE_45`, `DEGREE_90`, `DEGREE_180`, `DEGREE_270`, `DEGREE_360`.

### Validaciones y errores

Cada archivo recibido se valida por su **contenido**, no por la extensión ni el `Content-Type`: los endpoints de PDF comprueban la firma `%PDF-` y `image-to-pdf` comprueba que algún lector de imágenes de la JVM reconozca el archivo. Los parámetros se validan con anotaciones de Bean Validation:

| Parámetro | Regla |
|---|---|
| `file` / `files` | PDF válido (o imagen en `image-to-pdf`); `files` de `/merge/document` requiere al menos 2 |
| `start`, `end` | obligatorios, mínimo `1`, y dentro del rango de páginas del documento |
| `sizePerDocument` | mínimo `1` byte |
| `dpi` | entre `72` y `600` |
| `password` | no vacío (en Base64) |
| `watermark` | no vacío |
| `lang` | enum `OcrLanguage` (`SPANISH`, `ENGLISH`) |

Los errores los construye `GlobalExceptionHandler` con un `ProblemDetail` (JSON) y mensajes en español. Los errores de validación, los parámetros ausentes y los valores no válidos responden `400`; los fallos internos, `500` con un mensaje genérico.

```json
{
  "type": "/api/pdf/split/document",
  "title": "Bad Request",
  "status": 400,
  "detail": "La validación falló",
  "timestamp": "2026-12-02T18:31:26",
  "trace": "",
  "message": "La validación falló",
  "errors": { "sizePerDocument": "sizePerDocument debe ser al menos 1 byte" }
}
```

`errors` (parámetro → mensaje) solo aparece en errores de validación. `trace` es el identificador de traza del request (ver más abajo). El frontend [`react-pdf`](../react-pdf/README.md) muestra `message`, la lista de `errors` y `trace`.

### Ejemplos

```bash
# Rotar 90°
curl -X POST http://localhost:9097/api/pdf/rotate \
  -F "file=@documento.pdf" -F "angle=DEGREE_90" -OJ

# Extraer texto de las páginas 1 a 3
curl -X POST http://localhost:9097/api/pdf/extract/text/pages \
  -F "file=@documento.pdf" -F "start=1" -F "end=3"

# Quitar contraseña (la contraseña se envía en Base64)
curl -X POST http://localhost:9097/api/pdf/remove \
  -F "file=@protegido.pdf" -F "password=$(printf 'miClave' | base64)" -OJ

# PDF a Markdown con OCR forzado en español e inglés
curl -X POST http://localhost:9097/api/pdf/converter/pdf-to-markdown \
  -F "file=@escaneado.pdf" -F "ocr=ALWAYS" -F "lang=SPANISH" -F "lang=ENGLISH" -OJ

# Combinar varios PDF
curl -X POST http://localhost:9097/api/pdf/merge/document \
  -F "files=@a.pdf" -F "files=@b.pdf" -OJ
```

### Traza de cada request

`TraceFilter` (paquete `filters`) es un filtro de servlet que se ejecuta el primero de la cadena: guarda un identificador en el MDC de SLF4J bajo la clave `TRACE_TX` y lo devuelve en la cabecera `X-Trace-Id`. Si el cliente envía esa cabecera (`[A-Za-z0-9._-]`, hasta 64 caracteres) se reutiliza para correlacionar logs; si falta o no es válida, se genera un UUID. Se elimina del MDC al terminar el request (también si falla), de modo que cubre incluso errores previos al controlador, como un archivo que supera el límite de subida. Cada línea de log lo muestra (`logging.pattern.level` en `application.properties`) y el campo `trace` de los errores lleva el mismo valor.

### PDF a Markdown y OCR

`/converter/pdf-to-markdown` extrae el texto digital de cada página, detecta títulos, listas y párrafos, y devuelve Markdown (`text/markdown`). Además de `Content-Disposition`, responde con:

- `X-Page-Count`: total de páginas del PDF.
- `X-Ocr-Pages`: páginas (base 1, separadas por coma) procesadas con OCR.

`ocr` es el enum `OcrMode`: `AUTO` (OCR solo en páginas sin texto digital suficiente), `ALWAYS` (todas las páginas) o `NEVER` (solo texto digital). Si se omite, se usa `ocr.default-mode`. `lang` es el enum `OcrLanguage` (`SPANISH`, `ENGLISH`); se repite el parámetro (`lang=SPANISH&lang=ENGLISH`) o se separan con comas para usar varios. Si se omite, se usa `ocr.language` (`spa+eng`).

Configuración en `application.properties`:

| Propiedad | Por defecto | Descripción |
|---|---|---|
| `ocr.default-mode` | `AUTO` | Modo si la petición no indica otro |
| `ocr.tessdata-path` | `${TESSDATA_PREFIX:./tessdata}` | Carpeta con los `*.traineddata` |
| `ocr.language` | `spa+eng` | Idiomas por defecto |
| `ocr.dpi` | `300` | Resolución a la que se rasteriza cada página |
| `ocr.min-text-chars` | `20` | En `AUTO`, menos caracteres que esto envía la página a OCR |
| `ocr.min-confidence` | `30` | Descarta líneas OCR con confianza menor (0–100) |

Requiere Tesseract: la imagen Docker ya lo incluye; en local usa la carpeta `tessdata/` del módulo o define `TESSDATA_PREFIX`.

Formato de respuesta JSON:

```json
{ "content": "texto extraído…", "message": "OK" }
```

## Arquitectura

Capas: **controller → service → PDFBox**. Los endpoints que devuelven archivos escriben directamente en el `OutputStream` de la respuesta; los que generan varios archivos (`split`, `pdf-to-image`) devuelven una lista de `FilesDTO` que `ZipService` empaqueta.

```mermaid
classDiagram
    class PdfController
    class PdfEditService {
        <<interface>>
    }
    class PdfTextService {
        <<interface>>
    }
    class PdfConversionService {
        <<interface>>
    }
    class PdfSecurityService {
        <<interface>>
    }
    class PdfOptimizeService {
        <<interface>>
    }
    class ZipService {
        <<interface>>
    }
    class ZipServiceImpl
    class FilesDTO {
        String fileName
        String file
    }
    class ResponseDTO~T~ {
        T content
        String message
    }
    class Angles {
        <<enumeration>>
    }
    class FileTools {
        <<utility>>
    }
    class SwaggerConfig

    PdfController --> PdfEditService
    PdfController --> PdfTextService
    PdfController --> PdfConversionService
    PdfController --> PdfSecurityService
    PdfController --> PdfOptimizeService
    PdfController --> ZipService
    PdfController ..> Angles
    PdfController ..> FileTools
    PdfController ..> ResponseDTO
    PdfEditServiceImpl ..|> PdfEditService
    PdfTextServiceImpl ..|> PdfTextService
    PdfConversionServiceImpl ..|> PdfConversionService
    PdfSecurityServiceImpl ..|> PdfSecurityService
    PdfOptimizeServiceImpl ..|> PdfOptimizeService
    ZipServiceImpl ..|> ZipService
    PdfEditService ..> FilesDTO
    PdfConversionService ..> FilesDTO
    ZipService ..> FilesDTO
```

```mermaid
sequenceDiagram
    participant C as Cliente
    participant Ctl as PdfController
    participant S as PdfEditService
    participant Z as ZipService

    C->>Ctl: POST /split/document (file, sizePerDocument)
    Ctl->>S: split(file, size)
    S-->>Ctl: List<FilesDTO>
    Ctl->>Z: zip(files, response.getOutputStream())
    Ctl-->>C: 200 application/octet-stream (*_split.zip)
```

## Estructura

```
src/main/java/com/juniverse/pdf/
├── SbjPdfApplication.java
├── config/SwaggerConfig.java       # metadatos OpenAPI
├── controller/PdfController.java   # endpoints REST + validaciones con anotaciones
├── dto/                            # FilesDTO, ResponseDTO<T>, ConversionOptionsDTO, ConversionResultDTO, TextLineDTO, OcrPropertiesDTO
├── exception/                      # ServiceException, GlobalExceptionHandler (ProblemDetail)
├── filters/                        # TraceFilter (MDC TRACE_TX / cabecera X-Trace-Id)
├── service/                        # un servicio por capacidad (interfaz + implementación con PDFBox):
│   ├── PdfEditService              #   rotar, extraer páginas, unir, dividir, marca de agua
│   ├── PdfTextService              #   extraer texto
│   ├── PdfConversionService        #   PDF ↔ imágenes
│   ├── PdfSecurityService          #   quitar contraseña
│   ├── PdfOptimizeService          #   comprimir
│   ├── PdfToMarkdownConverter      #   PDF → Markdown (MarkdownRenderer + OcrEngine con Tesseract)
│   └── MarkdownJobService          #   PDF → Markdown en segundo plano (cola, archivos temporales, TTL)
├── enums/                          # Angles, OcrMode, OcrLanguage
└── utils/                          # FileToolsUtil, ValidatorUtil (PDF, imagen, páginas), Constants
```

## Pruebas

```bash
mvn test
```

`PdfControllerTest` prueba el endpoint `pdf-to-markdown` con MockMvc y `PdfServicesTest` prueba cada servicio con PDF generados en memoria (texto, rotación, extracción, unión, división, conversión a imagen, compresión, contraseña y marca de agua).

## Notas

- Un rango `start`/`end` fuera del documento o invertido responde `400` ("Rango de páginas no válido").
- Los mensajes de error van en español (la web está en español); los logs, en inglés.
- La compresión recomprime las imágenes embebidas como JPEG de menor calidad, por lo que es con pérdida.
- La conversión PDF → Word (`/converter/word`) está comentada y no se expone.
- La contraseña de `/remove` va en Base64 (solo codificación); usa HTTPS fuera de entornos locales.
- El límite de subida es de 100 MB por petición.
