# Report: options for exporting the ASCII result as an image

Date: 22 December 2026.

Task: after conversion, the user downloads an image of the ASCII result. By default the export format matches the uploaded file. The user can separately choose another format. First export set: JPEG, PNG, GIF, BMP, TIFF, and static WebP. GIF, TIFF, and WebP are one static frame. HEIC, AVIF, and SVG stay later. Stage 1 storage is ephemeral: the original is deleted after the request, so the export file must be assembled in the same request. Application code was not changed. Nothing was committed.

This report uses primary sources: JDK 25 Image I/O Javadoc, TwelveMonkeys 3.15.3 README and plugin wiki, WHATWG HTML canvas, Chromium / Firefox / WebKit source, WebKit Bugzilla, IBM Plex license and Design Language, SIL OFL, Google libwebp and `cwebp`, FFmpeg codec docs, ImageMagick format and license pages, Maven Central listings, and library READMEs. If a page could not be fetched, that is stated. Nothing below is legal advice.

Current stack used as the baseline:

- Backend: Java 25, Spring Boot 4.2.1, Gradle. `POST /api/convert` returns JSON `{ascii, width, height}`. TwelveMonkeys ImageIO 3.15.3 is on the classpath for JPEG, BMP, TIFF, and WebP **read**, plus contrib EXIF. JDK ImageIO is used for PNG and GIF. Grid ceiling is 400×400 cells. `CELL_ASPECT = 0.6 / 1.05`.
- Frontend: React 19, Vite 8, TypeScript. Preview is a `<pre class="sheet">` with IBM Plex Mono, `font-size: 12px`, `line-height: 1.05`. The page downloads TXT.
- Roadmap item 1: image download after conversion. Color of cells and PNG glyphs are later quality items. The current result is monochrome ASCII text.

A downloadable image is a raster of drawn glyphs. The converter today returns characters, not pixels. Every option below therefore needs a rasterizer. Color and per-glyph PNG stamps are out of scope for this step.

## Recommendation

**Pick server-side Java2D rendering of IBM Plex Mono, then ImageIO write for JPEG, PNG, GIF, BMP, and TIFF, plus a WebP encoder that the current stack does not have.**

For the WebP half of that pick, prefer **`com.soberlemur:sober-imageio-webp:1.0.0`** if a local encode of a sample sheet succeeds on this JDK 25 service. It is a pure-Java ImageIO writer, published on Maven Central on 15 December 2026, requires Java 25, and needs no JNI. If that check fails, fall back to Google **`cwebp`** (libwebp CLI) invoked with `ProcessBuilder` and an argument list.

Reasons:

1. JDK 25 ImageIO already writes BMP, GIF, JPEG, PNG, and TIFF. TwelveMonkeys 3.15.3 adds extended writers for JPEG, BMP, and TIFF. That covers five of the six first-export formats with libraries the service already ships.
2. TwelveMonkeys WebP is read-only. A separate writer is required for default-same-as-upload when the user uploaded WebP.
3. Canvas `toBlob` cannot emit GIF, BMP, or TIFF in Chromium, and Safari canvas cannot emit WebP. Browser-only export cannot honour “same format as the upload” for the first set.
4. The same server rasterizer is the missing piece for roadmap item 2 (ASCII video frames). A browser canvas does not produce those frames.
5. Stage 1 can assemble the file in the convert request: the ASCII grid is already in memory; the original raster is not needed after conversion.
6. IBM Plex is OFL 1.1. Bundling the Mono face on the server is allowed if the copyright and license travel with the font. Graphics drawn with the font are not themselves OFL works.

Oracle’s Image I/O tutorial says JPEG is a poor fit for text and screenshots. Default-same-as-upload for a JPEG original remains a product rule; PNG (or lossless WebP) will keep glyph edges cleaner.

## Shared facts for every option

### What the user downloads today

`ConvertController` accepts multipart `file`, `width`, optional `height`, `background`, and `ramp`, and returns `ConvertResponse(ascii, width, height)`. The page writes that text into a `<pre>` and offers a `.txt` download. There is no image export endpoint.

### JDK 25 ImageIO writers

Java SE 25 `javax.imageio` lists standard plug-ins that both read and write: BMP, GIF, JPEG, PNG, TIFF, WBMP. WebP is not in that table.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/package-summary.html

`ImageIO.getWriterFormatNames()` returns the informal format names of the registered writers.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageIO.html#getWriterFormatNames()

Check on this machine, OpenJDK 25.0.2 (`C:\Users\Ivane$$ence\.jdks\openjdk-25.0.2`), **without** the project’s TwelveMonkeys JARs on the classpath:

`JPG, jpg, tiff, bmp, BMP, gif, GIF, WBMP, png, PNG, JPEG, tif, TIF, TIFF, wbmp, jpeg`

WebP is absent. The same names appeared on the PATH OpenJDK 11.0.2, which is not the project toolchain.

The GIF writer guarantees lossless writing only when the image has one band, at most 8 bits per sample, and color components of at most 8 bits. A monochrome ASCII sheet can meet that after indexing. GIF metadata in JDK 25 caps logical screen width and height at 65535.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/package-summary.html  
https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/gif_metadata.html

Oracle’s “Writing/Saving an Image” tutorial (still the JDK 8 tutorial text, with a note that later JDKs exist) lists JPEG, PNG, GIF, BMP, and WBMP as always-present writers, and says JPEG is “not good for text, screenshots, or any application where the original image must be preserved exactly.” TIFF is a standard JDK 25 plug-in even though that older tutorial table omits it.

https://docs.oracle.com/javase/tutorial/2d/images/saveimage.html

### TwelveMonkeys 3.15.3 write support

The README at tag `twelvemonkeys-3.15.3`:

| Format | Read | Write |
| --- | --- | --- |
| JPEG | ✔ | ✔ |
| BMP | ✔ | ✔ |
| TIFF | ✔ | ✔ |
| BigTIFF | ✔ | ✔ |
| WebP | ✔ | - |

GIF, PNG, and WBMP “are already supported through the ImageIO API, using the JDK standard plugins.” For BMP, JPEG, and TIFF, TwelveMonkeys “provides extended format support and additional features.”

https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/README.md

Plugin wiki pages:

- JPEG write extensions include CMYK and YCCK. https://github.com/haraldk/TwelveMonkeys/wiki/JPEG-Plugin
- BMP: “Write support.” https://github.com/haraldk/TwelveMonkeys/wiki/BMP-Plugin
- TIFF write: uncompressed, PackBits, ZLib, Deflate, CCITT T4/T6, LZW, JPEG (type 7), predictor, multi-page, BigTIFF. https://github.com/haraldk/TwelveMonkeys/wiki/TIFF-Plugin
- WebP plugin page lists **read** support only (lossy VP8, lossless VP8L, lossy with lossless alpha, limited animation, standard metadata). It does not list write support. https://github.com/haraldk/TwelveMonkeys/wiki/WebP-Plugin

TwelveMonkeys 3.15.3 `imageio-webp` registers a reader SPI and, on the same tag, has no `javax.imageio.spi.ImageWriterSpi` service file (raw URL returned 404):

- Reader: `com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi`  
  https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-webp/src/main/resources/META-INF/services/javax.imageio.spi.ImageReaderSpi
- Writer SPI: https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-webp/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi — **404 Not Found**

Issue #659 “Support writing WebP format” is open, labelled “Sponsor needed.” On 20 September 2024 the maintainer wrote that write support is possible, that he has no spare time, and that a PR would be accepted. He also wrote that he has no plans to take the JNI route.

https://github.com/haraldk/TwelveMonkeys/issues/659

A local `ImageIO.getWriterFormatNames()` run **with** TwelveMonkeys 3.15.3 on the classpath was not executed: those JARs were not found under this user Gradle cache during the research.

### IBM Plex Mono: license, metrics, server-side use

IBM’s Plex repository: the typeface is open source under the Open Font License.

https://raw.githubusercontent.com/IBM/plex/master/README.md

`LICENSE.txt` in that repository: Copyright © 2017 IBM Corp. with Reserved Font Name “Plex”. The font is under SIL Open Font License 1.1. The OFL allows use, study, copy, merge, embed, modify, redistribute, and sale of modified and unmodified copies, with conditions. Fonts may be bundled, redistributed and/or sold with any software, provided each copy contains the copyright notice and the license. Documents created with the fonts are not themselves under the OFL.

https://raw.githubusercontent.com/IBM/plex/master/LICENSE.txt

SIL OFL FAQ 1.1:

- 1.1: OFL fonts may be used for any kind of design work, including graphics, with no extra permission.
- 1.3 / 1.4: fonts may be distributed with a program; the program need not be FLOSS.
- 1.9: fonts may be hosted on a server for an internal network.
- 1.13: creating a graphic with an OFL font does not put the artwork under the OFL.

https://openfontlicense.org/ofl-faq/

IBM Design Language: “The monospaced version of IBM Plex is especially designed to fit every glyph into a 600 unit space.”

https://www.ibm.com/design/language/typography/typeface/

The preview sheet uses `"IBM Plex Mono"`, `font-size: 12px`, `line-height: 1.05`. At 12 px, 600/1000 em is 7.2 px advance and the line box is 12.6 px. That is the same `0.6 / 1.05` already used for `CELL_ASPECT`. A 400×400 grid at preview metrics is therefore **2880 × 5040** pixels (14,515,200 pixels).

The frontend loads `@fontsource/ibm-plex-mono`. The file present in this workspace is `node_modules/@fontsource/ibm-plex-mono/files/ibm-plex-mono-latin-400-normal.woff`. This research did not re-parse that WOFF. JDK `Font.createFont` documents TrueType (and OpenType as its extension), not WOFF. A server rasterizer should bundle a TTF or OTF from IBM’s release, not the browser WOFF, unless a separate WOFF decoder is added.

JDK 25 `Font`: applications that require specific fonts can bundle them and instantiate them with `createFont`. `TRUETYPE_FONT` covers TrueType and OpenType. After `createFont`, `GraphicsEnvironment.registerFont` makes the face available to `Font` constructors. `createFont` itself returns a 1-point `PLAIN` font; size comes from `deriveFont`.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/Font.html

`FontMetrics.charWidth` and `stringWidth` measure advances. `getHeight()` is the standard line height.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/FontMetrics.html

`BufferedImage.createGraphics()` returns a `Graphics2D`. `TYPE_INT_RGB` packs 8-bit RGB into integer pixels. `TYPE_BYTE_GRAY` is unsigned 8-bit grayscale. `TYPE_BYTE_BINARY` can be a 1-bit black/white image.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/image/BufferedImage.html

`Graphics2D.drawString` draws text.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/Graphics2D.html

Oracle’s headless note: without a display, a Java SE application can still obtain font metrics, set fonts, draw strings, and create images. Headless mode is `java.awt.headless=true`.

https://www.oracle.com/technical-resources/articles/javase/headless.html

Logical fonts (`Monospaced` and the others) map to platform fonts and are not IBM Plex Mono. Matching the preview requires the bundled physical face.

### HTML canvas serialization

WHATWG HTML, `HTMLCanvasElement.toBlob` / `toDataURL` and `OffscreenCanvas.convertToBlob`:

- Default type is `image/png`. The same type is used if the given type is not supported.
- User agents **must** support PNG (`image/png`). They **may** support other types. If the requested type is not supported, the user agent **must** create a PNG.
- Authors can detect a `toDataURL` fallback by checking for a `data:image/png` prefix.
- For formats without alpha, the bitmap is composited onto opaque black.
- JPEG is the spec’s example of a type that may take a quality argument.

https://html.spec.whatwg.org/multipage/canvas.html#serialising-bitmaps-to-a-file

Canvas 2D `fillText` draws text with the context `font` (CSS font syntax, default `10px sans-serif`).

https://html.spec.whatwg.org/multipage/canvas.html#drawing-text-to-the-bitmap

The spec does **not** require GIF, BMP, TIFF, or WebP encoding.

### Browser encode support (first-party engines)

**Chromium** `MIMETypeRegistry::IsSupportedImageMIMETypeForEncoding` accepts only `image/jpeg`, `image/png`, and `image/webp`. `ImageEncoderUtils::ParseMimeType` maps those three names and nothing else. GIF, BMP, and TIFF are not canvas encode types.

https://chromium.googlesource.com/chromium/src/+/main/third_party/blink/renderer/platform/network/mime/mime_type_registry.cc  
https://chromium.googlesource.com/chromium/src/+/main/third_party/blink/renderer/platform/image-encoders/image_encoder_utils.cc

**Firefox** `ImageEncoder.cpp`: if no encoder exists for the requested type and the type is not `image/png`, Firefox falls back to PNG. Firefox ships `nsWebPEncoder.cpp`, which calls libwebp `WebPEncodeRGB` / `WebPEncodeLosslessRGB` (and the RGBA variants). Canvas quality is documented in `CanvasRenderingContextHelper.cpp` as valid for `image/jpeg` and `image/webp`.

https://searchfox.org/firefox-main/source/dom/base/ImageEncoder.cpp  
https://searchfox.org/firefox-main/source/image/encoders/webp/nsWebPEncoder.cpp  
https://searchfox.org/firefox-main/source/dom/canvas/CanvasRenderingContextHelper.cpp

**WebKit** `MIMETypeRegistry.cpp`:

- On Cocoa, encode types come from `CGImageDestinationCopyTypeIdentifiers()`.
- On Cairo builds, only PNG is listed.
- On Skia builds, PNG, JPEG, and WebP are listed.
- Unsupported requested types become `image/png`.

https://raw.githubusercontent.com/WebKit/WebKit/main/Source/WebCore/platform/MIMETypeRegistry.cpp

Safari / Apple Cocoa: WebKit bug 226950, resolved **WONTFIX**. Reporter: Safari `toDataURL` of `image/webp` returns PNG. WebKit engineer Said Abou-Hallawa, 16 June 2021: “This is because the underlying frameworks do not support WebP encoding.” On 12 December 2026, bug 335809 (canvas / OffscreenCanvas WebP encode) was marked a duplicate of 226950. In that duplicate, Alexey Proskuryakov wrote that a test of `CGImageDestinationCopyTypeIdentifiers()` did **not** list WebP.

https://bugs.webkit.org/show_bug.cgi?id=226950  
https://bugs.webkit.org/show_bug.cgi?id=335809

Can I use (MDN data, not a browser vendor): `toBlob` `image/jpeg` is supported in current Chrome, Edge, Firefox, and Safari. `toBlob` `image/webp` is supported in Chrome, Edge, and Firefox, and **not** in Safari 27.x. `toBlob` `image/png` matches the engines that implement `toBlob`.

https://caniuse.com/mdn-api_htmlcanvaselement_toblob_type_parameter_jpeg  
https://caniuse.com/mdn-api_htmlcanvaselement_toblob_type_parameter_webp  
https://caniuse.com/mdn-api_htmlcanvaselement_toblob_type_parameter_png

No Can I use table was found for canvas `image/gif`, `image/bmp`, or `image/tiff`. Combined with Chromium’s three-type encode list and the HTML “must PNG, may others” rule, canvas cannot be treated as a GIF/BMP/TIFF writer.

### Canvas size limits that matter for a 2880×5040 sheet

WebKit `CanvasBase::maxCanvasArea()`: iOS family `8192 * 8192`; otherwise `16384 * 16384`. Area is width × height. 2880 × 5040 = 14,515,200, which is under both caps.

https://raw.githubusercontent.com/WebKit/WebKit/main/Source/WebCore/html/CanvasBase.cpp

WebKit bug 271002 raised the iOS canvas area from 4096×4096 to 8192×8192 (March 2024).

https://bugs.webkit.org/show_bug.cgi?id=271002

Older Chromium sources used `kMaxCanvasArea = 32768 * 8192`. The current `main` `skia_utils.h` and `html_canvas_element.cc` fetched on 22 December 2026 no longer contain that constant. **The live Chromium area cap was not re-verified from current main.** 14.5 megapixels is far below the historical Chromium cap and below the current WebKit caps.

A canvas backing store is typically 4 bytes per pixel. 14,515,200 × 4 = 58,060,800 bytes, about 55.4 MiB, before the encoded blob. Mobile Safari can still fail from memory pressure even when the area check passes; that failure mode is not given a numeric budget in the fetched WebKit sources.

### Memory of a 400×400 glyph grid on the server

Using preview metrics (7.2 × 12.6 px per cell):

| Buffer | Bytes (approx.) |
| --- | --- |
| `TYPE_INT_RGB` / `TYPE_INT_ARGB` (4 bytes/pixel) | 58.1 MB |
| `TYPE_BYTE_GRAY` (1 byte/pixel) | 14.5 MB |
| `TYPE_BYTE_BINARY` 1-bit | 1.8 MB |

These are uncompressed raster sizes from the `BufferedImage` type definitions, not encoded file sizes. Encoded PNG/GIF of a two-tone sheet will usually be much smaller; uncompressed BMP will be close to the raster size plus a small header. A larger export font scales both dimensions, so memory grows with the square of the scale.

libwebp decode API: width and height range from 1 to 16383. Lossless WebP spec: 14-bit width/height, maximum 16384×16384. 2880×5040 fits both.

https://developers.google.com/speed/webp/docs/api  
https://developers.google.com/speed/webp/docs/webp_lossless_bitstream_specification

### Default-same-as-upload

The backend already sniffs JPEG, PNG, GIF, BMP, TIFF, and WebP magic in `ImageFormat`. The convert request still holds the upload bytes, so the server can choose the writer from that sniff (or from an explicit format field). The browser knows the original `File.type` / name, but it cannot emit every sniffed type.

GIF upload is one static frame on input; GIF export should likewise be one frame. TIFF export should be one IFD unless a later task asks for more.

### WebP encoders that primary sources actually document

**libwebp** (Google): simple encode API `WebPEncodeRGB` / `RGBA` / `BGR` / `BGRA` and lossless counterparts. Quality 0…100. Advanced API uses `WebPConfig` (`lossless`, `quality`, `method`). Documented against libwebp 1.6.0.

https://developers.google.com/speed/webp/docs/api

**`cwebp`**: compresses PNG, JPEG, TIFF, WebP, or raw Y'CbCr to a WebP file. `-lossless`, `-q`, `-preset text` among others. Animated PNG and WebP are not supported as input.

https://developers.google.com/speed/webp/docs/cwebp

**libwebp license**: BSD-style, Copyright Google Inc. Redistribution of source and binary is permitted with notice.

https://chromium.googlesource.com/webm/libwebp/+/refs/heads/main/COPYING

**FFmpeg `libwebp`**: “libwebp WebP Image encoder wrapper.” Lossy or lossless. Requires libwebp at FFmpeg build time. FFmpeg itself is LGPL 2.1 or later; optional GPL parts change the combined license. Invoking the `ffmpeg` binary is a separate process, not a link.

https://ffmpeg.org/ffmpeg-codecs.html  
https://ffmpeg.org/legal.html

**ImageMagick**: format table lists WEBP as RW and notes “Requires WEBP delegate library.” JPEG, PNG, GIF, BMP, TIFF are also RW. License is the ImageMagick License (Apache-style).

https://imagemagick.org/script/formats.php  
https://imagemagick.org/license/

**`org.sejda.imageio:webp-imageio` 0.1.6**: Maven Central, published 27 May 2020, Apache 2.0. README: fork of luciad/webp-imageio; native libs bundled; reader and writer; Windows 32/64, Linux 64, Mac 64. `ImageIO.write(image, "webp", file)` is the documented convenience path.

https://central.sonatype.com/artifact/org.sejda.imageio/webp-imageio  
https://raw.githubusercontent.com/sejda-pdf/webp-imageio/master/README.md

On JDK 24+, loading those natives is restricted native access (JEP 472). Warnings today; a future release can deny by default unless `--enable-native-access` is set.

https://openjdk.org/jeps/472

**NightMonkeys** README: `imageio-webp` is Read ✔, Write `-`. Only `imageio-heif` writes. Java 22+ and `--enable-native-access=ALL-UNNAMED`. Project is in maintenance mode.

https://raw.githubusercontent.com/gotson/NightMonkeys/master/README.md

**`com.soberlemur:sober-imageio-webp` 1.0.0**: Maven Central directory dated 15 December 2026. POM: pure Java ImageIO WebP writer, Java 25 compiler release, BSD-3-Clause, test dependency on TwelveMonkeys `imageio-webp` 3.15.3. README: no JNI; writer only; max 16383×16383; one image per file; AI-generated port of libwebp; claims byte-for-byte match with a pinned libwebp/`cwebp`. This research fetched the README, POM, and Maven listing. **It did not run the encoder.**

https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/  
https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/1.0.0/sober-imageio-webp-1.0.0.pom  
https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/master/README.md

`search.maven.org` Solr returned `numFound: 0` for that artifact on 22 December 2026. The repo1.maven.org listing is the evidence that 1.0.0 is published. The Sonatype Central HTML page `https://central.sonatype.com/artifact/com.soberlemur/sober-imageio-webp` returned 404.

### CLI process constraints

`ProcessBuilder` takes the program and arguments as a list of strings. It does not invoke a shell.

https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/ProcessBuilder.html

OWASP: command injection happens when unsafe user data is passed to a system shell. Java `Runtime.exec` is not C `system()`: it does not invoke the shell. Prefer an existing API when one exists.

https://owasp.org/www-community/attacks/Command_Injection

A `cwebp` or `ffmpeg` integration must pass a fixed binary path and fixed flags, never a user-controlled format string concatenated into a shell command. Temporary files must stay inside the request and be deleted afterwards, matching stage 1.

## Comparison

| | 1. Server Java2D + ImageIO | 2. Browser canvas `toBlob` | 3. Server Java2D + ImageIO + WebP encoder |
| --- | --- | --- | --- |
| User gets | Image file from the API | Image file built in the tab | Image file from the API, including WebP |
| Rendering | Server, headless Java2D | Browser, canvas `fillText` | Server, same as option 1 |
| JPEG | Yes, JDK (+ TwelveMonkeys) | Yes in current Chrome, Firefox, Safari; spec optional | Yes |
| PNG | Yes, JDK | Yes, required by HTML | Yes |
| GIF | Yes, JDK (indexed, one frame) | Not a Chromium encode type; not required by HTML | Yes |
| BMP | Yes, JDK / TwelveMonkeys | Not a Chromium encode type; not required by HTML | Yes |
| TIFF | Yes, JDK / TwelveMonkeys | Not a Chromium encode type; not required by HTML | Yes |
| WebP | No | Chrome/Firefox yes; Safari returns PNG | Yes, with a writer |
| Default = upload | Yes except WebP | No for GIF/BMP/TIFF; WebP fails on Safari | Yes |
| IBM Plex Mono | Must bundle TTF/OTF + OFL on the server | Already on the page via Fontsource | Same as option 1 |
| 400×400 at 12 px | ~15–58 MB raster on the server | ~55 MB canvas plus blob; iOS area cap is 8192² | Same as option 1, plus encoder buffers |
| New native / extra process | No | No | Only if `cwebp`/FFmpeg is chosen; sober stays in-process |
| Shared rasterizer with later video | Yes | No | Yes |

## Option 1. Server draws glyphs and writes with ImageIO

**What the user gets.** After convert, a downloadable JPEG, PNG, GIF, BMP, or TIFF of the ASCII sheet, drawn in IBM Plex Mono. WebP upload cannot round-trip to WebP.

**Where rendering happens.** Server. Headless Java2D is documented to draw text and create images without a display.

**Formats that can actually be written.**

- JPEG, PNG, GIF, BMP, TIFF: JDK 25 standard plug-ins (package summary and this machine’s `getWriterFormatNames()`).
- JPEG, BMP, TIFF: TwelveMonkeys 3.15.3 also writes, with extra JPEG/TIFF features (README and wiki).
- WebP: not written by JDK 25 or TwelveMonkeys 3.15.3 (README W = `-`; WebP wiki is read-only; issue #659 still open; no WebP `ImageWriterSpi` in the 3.15.3 plugin).

**Default-same-as-upload.** Feasible for JPEG, PNG, GIF, BMP, TIFF. Not feasible for WebP without option 3.

**Font / metrics.** Bundle IBM Plex Mono TTF/OTF and the OFL text. Load with `Font.createFont(TRUETYPE_FONT, stream)`, `deriveFont` to the export size, measure with `FontMetrics`. Use advance 0.6 em and line box 1.05 em so the sheet matches the preview. Do not use logical `Monospaced`. Antialiasing is a Java2D hint; the current product is still monochrome text, not coloured cells.

**Memory / 400×400.** At preview size, plan for about 15 MB gray or 58 MB RGB, plus the source raster if conversion and export share one request. Prefer gray or indexed buffers for a two-tone sheet. GIF export needs an indexed image.

**License and operations.** JDK and TwelveMonkeys stay in-process. OFL bundling rules apply to the font files. No new native library. Headless flag on a server JVM.

**What this project would add.** Font resource; a rasterizer type (keep classes ≤ 500 lines; records in their own files); an export response or a second endpoint that returns image bytes and `Content-Type`; format default from `ImageFormat` sniff plus an optional override; frontend download and format picker; tests that round-trip each writable format through ImageIO; GIF indexing; JPEG quality choice, with a note that JPEG softens text.

**Why it is not the full pick.** The first export set includes static WebP, and default-same-as-upload includes WebP uploads. Option 1 cannot write WebP.

## Option 2. Browser draws the already converted ASCII on canvas

**What the user gets.** A PNG in every supporting browser. JPEG in current Chrome, Firefox, and Safari. WebP in Chrome and Firefox. Safari silently returns PNG when WebP is requested. GIF, BMP, and TIFF files are not produced by canvas.

**Where rendering happens.** Browser. The page already has the ASCII string and IBM Plex Mono. Canvas `fillText` can draw that string. `toBlob` / `OffscreenCanvas.convertToBlob` encodes the bitmap.

**Formats that can actually be written.**

- PNG: required by WHATWG; Can I use marks current engines supported.
- JPEG: optional in the spec; Can I use and Chromium/Firefox/WebKit Skia lists include it.
- WebP: optional in the spec; Chromium and Firefox encode it; Safari/WebKit Cocoa does not (bug 226950 WONTFIX, reaffirmed 12 December 2026).
- GIF, BMP, TIFF: HTML does not require them; Chromium’s encode registry lists only JPEG, PNG, WebP. Treat them as unavailable.

**Default-same-as-upload.** Not feasible for the first set. A TIFF, BMP, or GIF upload cannot be downloaded as the same type from canvas. A WebP upload cannot be downloaded as WebP from Safari.

**Font / metrics.** Closest match to the preview, because the same Fontsource face and CSS metrics can be used. Canvas `font` must name `"IBM Plex Mono"` and the chosen pixel size. Device pixel ratio can scale the bitmap if the implementation multiplies by DPR; export code must set canvas width/height in pixels explicitly.

**Memory / 400×400.** About 55 MB for a 32-bit 2880×5040 canvas, plus the encoded blob. WebKit area caps allow that size. iOS can still kill the tab under memory pressure. `toBlob` is asynchronous.

**License and operations.** No new server native code. Font stays on the page origin. Third-party JS encoders for GIF/BMP/TIFF/WebP-on-Safari would add more licenses and a second raster path; they were not needed to evaluate the native canvas API.

**What this project would add.** Canvas layout that mirrors `.sheet`; `document.fonts.ready` before draw; `toBlob` with a check of `blob.type` against the requested MIME type; download; format picker that hides types the browser cannot emit. The API can stay JSON-only.

**Why it is weaker.** It cannot honour the first format set or default-same-as-upload. Video (roadmap item 2) still needs a server rasterizer. Safari WebP is a documented dead end.

## Option 3. Server Java2D + ImageIO, plus a real WebP encoder

**What the user gets.** The full first set: JPEG, PNG, GIF, BMP, TIFF, and static WebP, including default-same-as-upload for a WebP original.

**Where rendering happens.** Server, identical to option 1. The WebP encoder consumes that `BufferedImage` (or a PNG/TIFF temp file, for `cwebp`).

**Formats that can actually be written.** Same ImageIO set as option 1, plus WebP by one of:

| Encoder | Writes WebP | Evidence | Fit for this service |
| --- | --- | --- | --- |
| TwelveMonkeys 3.15.3 | No | README, wiki, missing writer SPI, issue #659 | Already used for read only |
| NightMonkeys `imageio-webp` | No | README Write `-` | Read-only; native access |
| JDK 25 ImageIO | No | Standard plug-in table; local writer names | No WebP |
| `sober-imageio-webp` 1.0.0 | Yes, per its README | Maven Central 1.0.0, Java 25, ImageIO writer | Best in-process candidate; **not executed here** |
| `cwebp` / libwebp | Yes | Google API and `cwebp` man page | Official encoder; extra binary |
| FFmpeg built with libwebp | Yes | FFmpeg `libwebp` encoder docs | Extra binary; useful if video later adopts FFmpeg |
| ImageMagick with WEBP delegate | Yes | formats.php WEBP RW | Extra binary and delegates |
| sejda `webp-imageio` 0.1.6 | Yes, per its README | Maven 2020, bundled natives | Stale natives; JNI warnings on JDK 25 |

**Default-same-as-upload.** Feasible for all six input types, once a WebP writer is present.

**Font / metrics.** Same as option 1.

**Memory / 400×400.** Same raster as option 1. libwebp and `cwebp` add encoder working memory. `cwebp -low_memory` is documented for lossy encodes. A 2880×5040 sheet is inside the 16383 WebP side limit. `cwebp` accepts PNG, JPEG, and TIFF as input, so the service can ImageIO-write a temp PNG and encode that, or pass pixels through a library API.

**License and operations.**

- sober: BSD-3-Clause plus libwebp BSD; stays inside the JVM; Java 25 matches this project; first release is one week old as of this report; AI-ported; must be encode-tested before shipping.
- `cwebp`: BSD; install the binary on the host; `ProcessBuilder` argument list; delete temps.
- FFmpeg: LGPL/GPL depending on the build; same process rules; one binary can later serve video.
- sejda: Apache 2.0 Java code, but native libs and JEP 472 apply; last Maven publish 2020.

**What this project would add.** Everything in option 1, plus one WebP writer, a WebP `Content-Type` (`image/webp`), and tests that a WebP upload can download as WebP. If `cwebp` is used: packaged binary or documented host install, timeouts, and cleanup.

**Why weaker WebP paths were dropped as the default.** TwelveMonkeys and NightMonkeys do not write WebP. sejda is an unmaintained JNI bundle. ImageMagick is a larger native stack than this still-image step needs. FFmpeg is justified if the next roadmap item already requires it; it is heavier than `cwebp` for a single still. Canvas WebP fails on Safari.

## Options dropped

- **Canvas as the only export path.** Cannot write GIF, BMP, or TIFF; Safari cannot write WebP.
- **DOM screenshot libraries** (`html2canvas` and similar). Extra dependency; page chrome and CSS can leak into the file; still no TIFF/BMP from the browser encoder.
- **TwelveMonkeys WebP write.** Not implemented; maintainer will not take JNI; issue tagged sponsor-needed.
- **NightMonkeys WebP write.** README says write is unsupported.
- **sejda / luciad `webp-imageio` as the first choice.** Writer exists, but Maven 0.1.6 is from 2020, natives are bundled per OS/arch, and JDK 25 warns on JNI.
- **Screenshot of the `<pre>` via the browser.** Same format limits as canvas, plus layout chrome.
- **Keeping the original raster on disk for a later export request.** Stage 1 deletes the original after the request. Export must finish in that request. After conversion, the ASCII grid is enough; the photo raster is not required to draw glyphs.
- **HEIC, AVIF, SVG export.** Roadmap places those later.
- **Colour cells and PNG glyph stamps.** Later quality items. This step can stay monochrome text.

## What this project would add (recommended path)

Backend:

1. Ship IBM Plex Mono TTF or OTF and `OFL.txt` as resources.
2. Add a rasterizer that draws the ASCII grid with that font, preview background, and cell metrics `0.6 em` by `1.05 em`.
3. Write JPEG, PNG, GIF, BMP, TIFF with `ImageIO` / `ImageWriter`, disposing the writer.
4. Write WebP with sober-imageio-webp after a local encode check, or with `cwebp`.
5. Choose the default format from the upload sniff; accept an explicit format override.
6. Return image bytes in the same convert request (or a follow-up in the same request cycle). Do not persist the original.
7. Keep each new class at or under 500 lines; each record in its own file.

Frontend:

1. Download control for the image, defaulting to the uploaded type.
2. Separate format picker for the first set.
3. Keep TXT download.

Tests: one encode/decode round-trip per format; WebP default when the upload was WebP; rejection of unknown formats; GIF is a single frame; file names stay on the existing sanitizer.

## Sources

### JDK and Java2D

- Java SE 25 `javax.imageio` package summary: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/package-summary.html
- `ImageIO.getWriterFormatNames()`: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageIO.html#getWriterFormatNames()
- GIF metadata: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/gif_metadata.html
- Oracle Image I/O tutorial, saving: https://docs.oracle.com/javase/tutorial/2d/images/saveimage.html
- `Font`: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/Font.html
- `FontMetrics`: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/FontMetrics.html
- `Graphics2D`: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/Graphics2D.html
- `BufferedImage`: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/image/BufferedImage.html
- Headless mode: https://www.oracle.com/technical-resources/articles/javase/headless.html
- `ProcessBuilder`: https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/ProcessBuilder.html
- JEP 472: https://openjdk.org/jeps/472

### TwelveMonkeys

- README 3.15.3: https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/README.md
- WebP plugin wiki: https://github.com/haraldk/TwelveMonkeys/wiki/WebP-Plugin
- JPEG plugin wiki: https://github.com/haraldk/TwelveMonkeys/wiki/JPEG-Plugin
- BMP plugin wiki: https://github.com/haraldk/TwelveMonkeys/wiki/BMP-Plugin
- TIFF plugin wiki: https://github.com/haraldk/TwelveMonkeys/wiki/TIFF-Plugin
- WebP reader SPI 3.15.3: https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-webp/src/main/resources/META-INF/services/javax.imageio.spi.ImageReaderSpi
- Write WebP issue: https://github.com/haraldk/TwelveMonkeys/issues/659

### HTML, browsers, canvas limits

- WHATWG canvas: https://html.spec.whatwg.org/multipage/canvas.html
- Chromium encode MIME types: https://chromium.googlesource.com/chromium/src/+/main/third_party/blink/renderer/platform/network/mime/mime_type_registry.cc
- Chromium `ImageEncoderUtils`: https://chromium.googlesource.com/chromium/src/+/main/third_party/blink/renderer/platform/image-encoders/image_encoder_utils.cc
- Firefox `ImageEncoder.cpp`: https://searchfox.org/firefox-main/source/dom/base/ImageEncoder.cpp
- Firefox WebP encoder: https://searchfox.org/firefox-main/source/image/encoders/webp/nsWebPEncoder.cpp
- Firefox canvas quality types: https://searchfox.org/firefox-main/source/dom/canvas/CanvasRenderingContextHelper.cpp
- WebKit MIME encode list: https://raw.githubusercontent.com/WebKit/WebKit/main/Source/WebCore/platform/MIMETypeRegistry.cpp
- WebKit canvas area: https://raw.githubusercontent.com/WebKit/WebKit/main/Source/WebCore/html/CanvasBase.cpp
- WebKit bug 226950: https://bugs.webkit.org/show_bug.cgi?id=226950
- WebKit bug 335809: https://bugs.webkit.org/show_bug.cgi?id=335809
- WebKit bug 271002: https://bugs.webkit.org/show_bug.cgi?id=271002
- Can I use JPEG / WebP / PNG `toBlob`:  
  https://caniuse.com/mdn-api_htmlcanvaselement_toblob_type_parameter_jpeg  
  https://caniuse.com/mdn-api_htmlcanvaselement_toblob_type_parameter_webp  
  https://caniuse.com/mdn-api_htmlcanvaselement_toblob_type_parameter_png

### Fonts

- IBM Plex README: https://raw.githubusercontent.com/IBM/plex/master/README.md
- IBM Plex LICENSE: https://raw.githubusercontent.com/IBM/plex/master/LICENSE.txt
- IBM Design Language typeface: https://www.ibm.com/design/language/typography/typeface/
- SIL OFL: https://openfontlicense.org/
- SIL OFL FAQ: https://openfontlicense.org/ofl-faq/

### WebP and other encoders

- libwebp API: https://developers.google.com/speed/webp/docs/api
- `cwebp`: https://developers.google.com/speed/webp/docs/cwebp
- libwebp COPYING: https://chromium.googlesource.com/webm/libwebp/+/refs/heads/main/COPYING
- WebP lossless spec: https://developers.google.com/speed/webp/docs/webp_lossless_bitstream_specification
- FFmpeg codecs (`libwebp`): https://ffmpeg.org/ffmpeg-codecs.html
- FFmpeg license: https://ffmpeg.org/legal.html
- ImageMagick formats: https://imagemagick.org/script/formats.php
- ImageMagick license: https://imagemagick.org/license/
- sejda webp-imageio Maven: https://central.sonatype.com/artifact/org.sejda.imageio/webp-imageio
- sejda README: https://raw.githubusercontent.com/sejda-pdf/webp-imageio/master/README.md
- NightMonkeys README: https://raw.githubusercontent.com/gotson/NightMonkeys/master/README.md
- sober-imageio-webp README: https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/master/README.md
- sober Maven listing: https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/1.0.0/
- sober POM: https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/1.0.0/sober-imageio-webp-1.0.0.pom
- OWASP command injection: https://owasp.org/www-community/attacks/Command_Injection

### Project files

- `docs/roadmap.md`, `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`, `ConvertController.java`, `ConvertResponse.java`, `ImageFormat.java`, `build.gradle.kts`
- Frontend: `src/App.tsx`, `src/App.css`, `src/gridHeight.ts`, `package.json`

## Sources that could not be fully verified

- GitHub HTML for `IBM/plex`, `sejda-pdf/webp-imageio`, `gotson/NightMonkeys`, and `soberlemur/sober-imageio-webp` returned thin repository shells. Raw README / LICENSE URLs were used instead.
- GitHub HTML for the TwelveMonkeys README (master and tag `twelvemonkeys-3.15.3`) returned an empty source block. The raw README URLs were used. Tag `v3.15.3` raw README returned 404; tag `twelvemonkeys-3.15.3` succeeded.
- TwelveMonkeys 3.15.3 `ImageWriterSpi` for WebP returned 404, which is consistent with a reader-only plugin, but the 404 itself is not a signed statement from the maintainer.
- `ImageIO.getWriterFormatNames()` was run on OpenJDK 25.0.2 **without** TwelveMonkeys JARs. Those JARs were not found in the local Gradle cache during this research, so a plugin-loaded writer list was not measured.
- `sober-imageio-webp` 1.0.0 was not executed. Maven `search.maven.org` returned no hits; `repo1.maven.org` lists 1.0.0. The Sonatype Central HTML artifact page returned 404.
- The Fontsource WOFF on disk was not re-parsed for `hmtx` advances. Metrics in this report follow IBM’s 600-unit statement and the project’s existing `CELL_ASPECT` / `.sheet` CSS.
- Current Chromium `main` canvas **area** cap was not found in the fetched `html_canvas_element.cc` or `skia_utils.h`. Historical Chromium sources used `32768 * 8192`. WebKit’s current area cap was read from source.
- Firefox’s 32767 width/height cap is quoted in Chromium and WebKit comments. Firefox source for that constant was not fetched (`gfxPrefs.h` 404).
- Apple `CGImageDestinationCopyTypeIdentifiers()` was not run on this Windows machine. The Safari WebP-encode claim rests on WebKit bugs 226950 and 335809 and on Can I use.
- Can I use has no tables for canvas GIF, BMP, or TIFF encode. Those types are treated as unsupported because HTML does not require them and Chromium’s encode list omits them.
- Whether a given Windows `cwebp`, `ffmpeg`, or ImageMagick install on a future host actually includes WebP encode must be checked on that binary.
- IBM Design Language says alternative licensing may be needed when embedding Plex; the downloadable font files carry the OFL. This report follows the OFL text shipped with IBM/plex, not a separate IBM commercial license.
