# Verification: ASCII image export options

Date: 22 December 2026.

This file re-checks the three implementation options in [image-export-options.md](image-export-options.md) against primary sources. The earlier report was left unchanged: this pass found no factual error that required rewriting it. Application code was not changed. Nothing was committed. Nothing below is legal advice.

Baseline from this repository: Java 25 toolchain, Spring Boot 4.2.1, `POST /api/convert` returns JSON `{ascii, width, height}` (`build.gradle.kts`, `ConvertController.java`, `ConvertResponse.java`). TwelveMonkeys 3.15.3 is on the classpath for JPEG, BMP, TIFF, and WebP read (`build.gradle.kts`). The frontend preview uses `"IBM Plex Mono"`, `font-size: 12px`, `line-height: 1.05`, and the page downloads TXT (`ascii-converter-front` `src/App.css`, `src/App.tsx`). On 22 December 2026 the user chose server-side IBM Plex Mono rendering plus ImageIO for JPEG/PNG/GIF/BMP/TIFF, and a WebP encoder immediately. The design draft proposes WebP via FFmpeg+libwebp (`docs/plans/2026-12-22-export-and-video-design.md`, `docs/roadmap.md`).

A downloadable image is a raster of drawn glyphs. The converter today returns characters, not pixels.

## Top 3 after re-check

| Rank | Option | Why it still ranks here |
| --- | --- | --- |
| 1 | Server Java2D + ImageIO + a WebP encoder | JDK 25 ImageIO wrote JPEG, PNG, GIF, BMP, and TIFF on this machine. TwelveMonkeys 3.15.3 still does not write WebP. A separate writer covers default-same-as-upload for a WebP original. The same rasterizer is the missing piece for later ASCII video frames. |
| 2 | Server Java2D + ImageIO only | Same five ImageIO formats, executed here. WebP upload cannot round-trip to WebP. |
| 3 | Browser canvas `toBlob` | WHATWG requires PNG and allows other types. Chromium encodes JPEG, PNG, and WebP. Safari canvas WebP remains WONTFIX. GIF, BMP, and TIFF are not canvas encode types in Chromium. |

## Recommendation

Keep **server-side Java2D rendering of IBM Plex Mono, ImageIO write for JPEG, PNG, GIF, BMP, and TIFF, and a WebP encoder**.

For the WebP half, this pass executed three writers on the same 288×126 sheet:

- `com.soberlemur:sober-imageio-webp:1.0.0` wrote a file that TwelveMonkeys read back and that `dwebp` decoded. Default lossy output and lossless output matched `cwebp` 1.6.0 byte for byte on that sheet. A 2880×5040 gray sheet also encoded and decoded.
- Official Google `cwebp` 1.6.0 encoded the same PNG lossless and with `-preset text`.
- A Windows FFmpeg 9.1 essentials build linked from ffmpeg.org, with `--enable-libwebp`, encoded the same PNG. Lossless output matched `cwebp` byte for byte. `-preset text -quality 90` produced a 1034-byte file of the same size as `cwebp -preset text -q 90`, with a different SHA-256.

If the service will already install FFmpeg for roadmap item 2, using that same CLI for still WebP matches the design draft and avoids a second encoder. If image export must ship before FFmpeg is on the host, sober is now encode-tested on this JDK 25 machine and stays in-process. `cwebp` remains the official CLI fallback.

Reasons confirmed on this pass:

1. JDK 25 `javax.imageio` still lists BMP, GIF, JPEG, PNG, TIFF, and WBMP as standard read/write plug-ins. WebP is absent. Local `ImageIO.getWriterFormatNames()` without plugins: `JPG, jpg, tiff, bmp, BMP, gif, GIF, WBMP, png, PNG, JPEG, tif, TIF, TIFF, wbmp, jpeg`.
2. TwelveMonkeys 3.15.3 README still marks WebP write as `-`. The published `imageio-webp-3.15.3.jar` contains `ImageReaderSpi` and no `ImageWriterSpi`. With those plugins loaded, writer names added `bigtiff` / `ico` and still omitted WebP; WebP readers appeared.
3. Canvas cannot honour “same format as the upload” for GIF, BMP, or TIFF, and Safari still returns PNG when WebP is requested.
4. Stage 1 still deletes the original after the request, so the export file must be assembled in that request. After conversion the ASCII grid is enough to draw glyphs.

Oracle’s Image I/O tutorial still says JPEG is “not good for text, screenshots, or any application where the original image must be preserved exactly.” Default-same-as-upload for a JPEG original remains a product rule.

## Executed versus documented

| Check | Result | How |
| --- | --- | --- |
| JDK 25 writer names, no plugins | Executed | OpenJDK 25.0.2, `C:\Users\Ivane$$ence\.jdks\openjdk-25.0.2` |
| JDK 25 write/read PNG, JPEG, BMP, TIFF, GIF | Executed | Headless `ImageIO.write` of a 288×126 sheet; each file read back at 288×126 |
| JDK 25 WebP write | Executed | `ImageIO.write(..., "webp", ...)` returned `false`; no file created |
| TwelveMonkeys 3.15.3 on classpath | Executed | JARs from this session’s Gradle cache; `scanForPlugins()` |
| TwelveMonkeys WebP write | Executed | `webpWriters=0`; write returned `false` |
| TwelveMonkeys WebP read | Executed | `com.twelvemonkeys.imageio.plugins.webp.WebPImageReader` |
| TwelveMonkeys 3.15.3 WebP `ImageWriterSpi` in the published JAR | Executed | `jar tf` listed only `META-INF/services/javax.imageio.spi.ImageReaderSpi` |
| sober-imageio-webp 1.0.0 encode | Executed | JAR SHA-256 matched Maven `jar.sha256`; writer `com.soberlemur.webp.imageio.WebPImageWriter` |
| sober default and lossless vs `cwebp` | Executed | Same PNG: default 762 bytes, SHA-256 match; lossless 522 bytes, SHA-256 match |
| sober 2880×5040 `TYPE_BYTE_GRAY` | Executed | write 26,802 bytes in 1,565 ms; ImageIO and `dwebp` read 2880×5040 |
| Official `cwebp` 1.6.0 | Executed | Google Windows x64 zip; `-version` printed `1.6.0` |
| FFmpeg libwebp encode | Executed | gyan.dev `ffmpeg-9.1-essentials_build`; zip SHA-256 matched the published sidecar; `ffmpeg -encoders` listed `libwebp` |
| IBM Plex Mono TTF loaded with `Font.createFont` | Documented only | Encode probes used `Font.MONOSPACED` |
| Browser `toBlob` in Chrome, Firefox, or Safari | Documented only | Engine source and WebKit bugs; no browser run on this pass |
| Apple `CGImageDestinationCopyTypeIdentifiers()` | Documented only | Windows machine; claim rests on WebKit bugs 226950 and 335809 |
| Production host `ffmpeg` / `cwebp` install | Not present on PATH | `where.exe` found neither; binaries were downloaded into a temp directory for this check |
| sejda `webp-imageio` encode | Documented only | Not executed |
| ImageMagick WebP encode | Documented only | `magick` not on PATH; not executed |

Temporary encode files lived under `C:\Users\Ivane$$ence\AppData\Local\Temp\ascii-export-verify-2026-12-22`. They are not part of the repository.

## Option A. Server Java2D + ImageIO

**What the user gets.** JPEG, PNG, GIF, BMP, or TIFF of the ASCII sheet. WebP upload cannot download as WebP.

**Executed.** Headless OpenJDK 25.0.2 drew a sheet with `Graphics2D.drawString` and wrote:

| Format | `ImageIO.write` | Bytes | Read-back reader |
| --- | --- | --- | --- |
| PNG | true | 1564 | `com.sun.imageio.plugins.png.PNGImageReader` |
| JPEG | true | 1875 | `com.sun.imageio.plugins.jpeg.JPEGImageReader` without plugins; TwelveMonkeys `JPEGImageReader` with plugins |
| BMP | true | 108918 | JDK BMP reader without plugins; TwelveMonkeys `BMPImageReader` with plugins |
| TIFF | true | 109160 without plugins; 109057 with plugins | JDK TIFF reader without plugins; TwelveMonkeys `TIFFImageReader` with plugins |
| GIF indexed | true | 552 | `com.sun.imageio.plugins.gif.GIFImageReader` |
| GIF from `TYPE_INT_RGB` | true | 1247 | same GIF reader |
| WebP | false | no file | no WebP reader without plugins |

GIF write of both an indexed image and an RGB image succeeded on this sheet. The JDK package summary still guarantees lossless GIF writing only for one band, at most 8 bits per sample, and color components of at most 8 bits. GIF metadata still caps logical screen width and height at 65535.

**Documented.** Java2D headless mode can obtain font metrics, set fonts, draw strings, and create images. `Font.createFont` accepts TrueType and OpenType, not WOFF. IBM Plex is OFL 1.1; bundling requires the copyright notice and license; graphics drawn with the font are not OFL works. IBM Design Language: Mono glyphs fit a 600-unit space. Preview CSS is 12 px / 1.05, matching `CELL_ASPECT = 0.6 / 1.05`. A 400×400 grid at those metrics is 2880×5040.

**Why it is not the full pick.** The first export set includes static WebP.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/package-summary.html  
https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageIO.html#getWriterFormatNames()  
https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/gif_metadata.html  
https://docs.oracle.com/javase/tutorial/2d/images/saveimage.html  
https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/Font.html  
https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/FontMetrics.html  
https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/Graphics2D.html  
https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/image/BufferedImage.html  
https://www.oracle.com/technical-resources/articles/javase/headless.html  
https://raw.githubusercontent.com/IBM/plex/master/LICENSE.txt  
https://raw.githubusercontent.com/IBM/plex/master/README.md  
https://www.ibm.com/design/language/typography/typeface/  
https://openfontlicense.org/ofl-faq/

## Option B. Browser canvas `toBlob`

**What the user gets.** PNG in every supporting browser. JPEG where the engine implements it. WebP in Chromium and Firefox. Safari returns PNG when WebP is requested. GIF, BMP, and TIFF files are not produced by Chromium canvas encode.

**Documented, not executed in a browser on this pass.**

WHATWG: default type `image/png`; user agents must support PNG and may support other types; unsupported types become PNG. `fillText` draws text.

https://html.spec.whatwg.org/multipage/canvas.html#serialising-bitmaps-to-a-file  
https://html.spec.whatwg.org/multipage/canvas.html#drawing-text-to-the-bitmap

Chromium `MIMETypeRegistry::IsSupportedImageMIMETypeForEncoding` accepts only `image/jpeg`, `image/png`, and `image/webp`. `ImageEncoderUtils::ParseMimeType` maps those three names.

https://chromium.googlesource.com/chromium/src/+/main/third_party/blink/renderer/platform/network/mime/mime_type_registry.cc  
https://chromium.googlesource.com/chromium/src/+/main/third_party/blink/renderer/platform/image-encoders/image_encoder_utils.cc

Firefox `ImageEncoder::GetImageEncoder`: if no encoder exists and the type is not `image/png`, Firefox falls back to PNG. `nsWebPEncoder.cpp` calls `WebPEncodeRGB` / `WebPEncodeLosslessRGB` and the RGBA variants. Canvas quality is valid for `image/jpeg` and `image/webp`.

https://searchfox.org/firefox-main/source/dom/base/ImageEncoder.cpp  
https://searchfox.org/firefox-main/source/image/encoders/webp/nsWebPEncoder.cpp  
https://searchfox.org/firefox-main/source/dom/canvas/CanvasRenderingContextHelper.cpp

WebKit `supportedImageMIMETypesForEncoding()`:

- Cocoa: types from `CGImageDestinationCopyTypeIdentifiers()`.
- `USE(CG)` non-Cocoa: PNG, JPEG, and GIF.
- Cairo: PNG only.
- Skia: PNG, JPEG, and WebP.
- Unsupported requested types become `image/png`.

https://raw.githubusercontent.com/WebKit/WebKit/main/Source/WebCore/platform/MIMETypeRegistry.cpp

The earlier report summarized Cocoa, Cairo, and Skia. This pass also read the Windows CG branch, which lists GIF. That branch is not Safari on Apple platforms. Safari canvas WebP remains the product constraint.

WebKit bug 226950 is RESOLVED WONTFIX. Said Abou-Hallawa, 16 June 2021: “This is because the underlying frameworks do not support WebP encoding.” On 12 December 2026, bug 335809 was marked a duplicate. Alexey Proskuryakov wrote that `CGImageDestinationCopyTypeIdentifiers()` did not list WebP. The 335809 reporter claimed Apple ImageIO already encodes WebP; the WebKit engineer’s test is the primary statement used here.

https://bugs.webkit.org/show_bug.cgi?id=226950  
https://bugs.webkit.org/show_bug.cgi?id=335809

WebKit `CanvasBase::maxCanvasArea()`: iOS family `8192 * 8192`; otherwise `16384 * 16384`. 2880 × 5040 = 14,515,200, under both caps.

https://raw.githubusercontent.com/WebKit/WebKit/main/Source/WebCore/html/CanvasBase.cpp

Current Chromium `main` `html_canvas_element.cc` and `skia_utils.h` fetched on this date still do not contain a canvas area constant. The live Chromium area cap remains unverified from current main.

**Why it is weaker.** It cannot honour the first format set or default-same-as-upload. Video still needs a server rasterizer.

## Option C. Server Java2D + ImageIO + WebP encoder

**What the user gets.** The full first set, including default-same-as-upload for a WebP original.

**Where rendering happens.** Server, identical to option A. The WebP encoder consumes that raster, or a PNG temp file for `cwebp` / FFmpeg.

### TwelveMonkeys 3.15.3 write support

README at tag `twelvemonkeys-3.15.3`: WebP read ✔, write `-`. JPEG, BMP, and TIFF write ✔. GIF, PNG, and WBMP come from the JDK.

https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/README.md

Wiki: WebP page lists read support only. JPEG write extensions include CMYK and YCCK. BMP: “Write support.” TIFF write includes uncompressed, PackBits, ZLib, Deflate, CCITT, LZW, JPEG, predictor, multi-page, BigTIFF.

https://github.com/haraldk/TwelveMonkeys/wiki/WebP-Plugin  
https://github.com/haraldk/TwelveMonkeys/wiki/JPEG-Plugin  
https://github.com/haraldk/TwelveMonkeys/wiki/BMP-Plugin  
https://github.com/haraldk/TwelveMonkeys/wiki/TIFF-Plugin

Tag sources:

- WebP reader SPI: `com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi`  
  https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-webp/src/main/resources/META-INF/services/javax.imageio.spi.ImageReaderSpi
- WebP writer SPI URL: 404  
  https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-webp/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi
- JPEG writer SPI: `com.twelvemonkeys.imageio.plugins.jpeg.JPEGImageWriterSpi`
- BMP writer SPI: `BMPImageWriterSpi` and `ICOImageWriterSpi`
- TIFF writer SPI: `TIFFImageWriterSpi` and `BigTIFFImageWriterSpi`

https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-jpeg/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi  
https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-bmp/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi  
https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-tiff/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi

Published `imageio-webp-3.15.3.jar` on Maven Central is dated 2026-10-06. `jar tf` of the Gradle-cached copy listed `ImageReaderSpi` and `WebPImageReaderSpi.class`, and no writer SPI or writer class.

https://repo1.maven.org/maven2/com/twelvemonkeys/imageio/imageio-webp/3.15.3/

`imageio-webp` 3.15.3 POM configures the Felix bundle plugin with `osgi.serviceloader=javax.imageio.spi.ImageReaderSpi` only.

https://repo1.maven.org/maven2/com/twelvemonkeys/imageio/imageio-webp/3.15.3/imageio-webp-3.15.3.pom

Issue #659 remains open, labelled “Sponsor needed.” On 20 September 2024 the maintainer wrote that write support is possible, that he has no spare time, and that a PR would be accepted. He also wrote that he has no plans to take the JNI route.

https://github.com/haraldk/TwelveMonkeys/issues/659

NightMonkeys README: `imageio-webp` Read ✔, Write `-`. Maintenance mode. Java 22+ and `--enable-native-access=ALL-UNNAMED`.

https://raw.githubusercontent.com/gotson/NightMonkeys/master/README.md

### sober-imageio-webp 1.0.0

Maven `repo1.maven.org` lists 1.0.0 dated 2026-12-15. Metadata `lastUpdated` is `20261215161248`. POM: pure Java ImageIO WebP writer, compiler release 25, BSD-3-Clause, test dependency TwelveMonkeys `imageio-webp` 3.15.3, `libwebp.commit` `c046d498aa287ee34477c3003099acd7b93bf508`.

https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/  
https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/maven-metadata.xml  
https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/1.0.0/sober-imageio-webp-1.0.0.pom  
https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/1.0.0/sober-imageio-webp-1.0.0.jar.sha256

`search.maven.org` Solr still returned `numFound: 0` on this date. The Sonatype Central HTML artifact page still returned 404. The repo1 listing and the downloaded JAR are the publication evidence.

Tag `v1.0.0` README: writer only, no JNI, Java 25, max 16383×16383, one image per file, AI-generated port of libwebp, claims the same bytes as `cwebp` built from libwebp `c046d498`. Default `ImageIO.write` is lossy quality 75. `WebPWriteParam` can select `LOSSLESS`.

https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/v1.0.0/README.md  
https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/v1.0.0/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi

The `master` README fetched on this date still names libwebp commit `37320ddc`. The published 1.0.0 tag and POM name `c046d498`. This verification uses the 1.0.0 tag and POM, not master.

https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/master/README.md

Executed: downloaded JAR size 415,308 bytes; SHA-256 `de93a931abcb7af228c0f213af92af1baafecc13a80ea95fe3c9c4ce33c1fd31` matched Maven. SPI file contains `com.soberlemur.webp.imageio.WebPImageWriterSpi`. Class-file major version 69 (Java 25). With TwelveMonkeys + sober on the classpath, `ImageIO.write` produced a 762-byte lossy WebP (`RIFF....WEBPVP8 `) that TwelveMonkeys and `dwebp` decoded as 288×126. Lossless `WebPWriteParam` produced a 522-byte `VP8L` file. Those two outputs matched `cwebp` 1.6.0 on the same PNG. A 2880×5040 gray image encoded in 1,565 ms and decoded.

This pass did not run sober’s own `mvn verify` golden suite, and did not compare a photographic corpus.

### cwebp / libwebp

Google `cwebp` man page: input PNG, JPEG, TIFF, WebP, or raw Y'CbCr; `-lossless`, `-q`, `-preset text`. Animated PNG and WebP are not supported as input. Page last updated 2025-08-07 UTC.

https://developers.google.com/speed/webp/docs/cwebp

Precompiled utilities page: `libwebp-1.6.0-windows-x64.zip` contains `cwebp`, `dwebp`, and the other tools.

https://developers.google.com/speed/webp/docs/precompiled  
https://developers.google.com/speed/webp/download  
https://storage.googleapis.com/downloads.webmproject.org/releases/webp/libwebp-1.6.0-windows-x64.zip

libwebp API: encode width and height 1 to 16383. Lossless spec: 14-bit width/height, maximum 16384×16384. COPYING is the BSD-style Google license.

https://developers.google.com/speed/webp/docs/api  
https://developers.google.com/speed/webp/docs/webp_lossless_bitstream_specification  
https://chromium.googlesource.com/webm/libwebp/+/refs/heads/main/COPYING

Executed: `cwebp -version` printed `1.6.0`. Lossless encode of the sample PNG wrote 522 bytes; `dwebp` reported lossless 288×126. `-preset text -q 90` wrote 1034 bytes. Default encode wrote 762 bytes.

`cwebp` and `ffmpeg` were not on PATH before this download. A future host still needs the binary installed.

### FFmpeg libwebp

FFmpeg codec docs: `libwebp` is the “libwebp WebP Image encoder wrapper.” Lossy or lossless. Requires libwebp. Options include `-lossless`, `-quality`, `-preset text`.

https://ffmpeg.org/ffmpeg-codecs.html  
https://ffmpeg.org/ffmpeg-all.html#libwebp

FFmpeg legal page: LGPL 2.1 or later; optional GPL parts change the combined license. Invoking the `ffmpeg` binary is a separate process, not a link. ffmpeg.org download page: FFmpeg provides source; Windows executables listed there are gyan.dev and BtbN builds. Latest stable listed on this date: 9.1, released 2026-11-20.

https://ffmpeg.org/legal.html  
https://ffmpeg.org/download.html

gyan.dev essentials build page lists `libwebp` among essentials libraries, and states the builds are GPLv3.

https://www.gyan.dev/ffmpeg/builds/

Executed: downloaded `ffmpeg-release-essentials.zip` (119,467,219 bytes). SHA-256 `b9bbbb3acece000cbeec994f856649354e52c773807841e78908374b24d658fd` matched the published sidecar. `ffmpeg -version` reported `9.1-essentials_build-www.gyan.dev` and `--enable-libwebp --enable-gpl`. `-encoders` listed `libwebp` and `libwebp_anim`. Lossless encode of the sample PNG wrote 522 bytes and matched `cwebp` lossless SHA-256. `-c:v libwebp -preset text -quality 90` wrote 1034 bytes; SHA-256 differed from `cwebp -preset text -q 90`. `dwebp` decoded the FFmpeg lossless file as 288×126 lossless.

This is one third-party Windows build. The binary a deployment actually installs must be checked with `ffmpeg -encoders` on that host. The design draft’s “FFmpeg without libwebp → WebP export error” path was not executed, because this build included libwebp.

### Other writers, documented only

sejda `org.sejda.imageio:webp-imageio` 0.1.6: Maven Central, published 27 May 2020, Apache 2.0, native libs bundled, reader and writer. Not executed. JDK 24+ JNI loading is restricted native access under JEP 472.

https://central.sonatype.com/artifact/org.sejda.imageio/webp-imageio  
https://raw.githubusercontent.com/sejda-pdf/webp-imageio/master/README.md  
https://openjdk.org/jeps/472

### CLI process constraints

`ProcessBuilder` takes the program and arguments as a list of strings.

https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/ProcessBuilder.html

OWASP: command injection happens when unsafe user data is passed to a system shell. Java `Runtime.exec` does not invoke the shell.

https://owasp.org/www-community/attacks/Command_Injection

A `cwebp` or `ffmpeg` integration must pass a fixed binary path and fixed flags. Temporary files must stay inside the request and be deleted afterwards.

## What remains unverified

- Canvas `toBlob` was not run in Chrome, Firefox, or Safari on this pass.
- Apple `CGImageDestinationCopyTypeIdentifiers()` was not run.
- Current Chromium canvas area cap was not found in the fetched `html_canvas_element.cc` or `skia_utils.h`.
- IBM Plex Mono TTF/OTF was not loaded with `Font.createFont`. Encode probes used logical `Monospaced`. The Fontsource WOFF on the frontend was not re-parsed.
- sober’s own golden tests and photographic corpus were not run. Byte-for-byte match with `cwebp` was measured on one 288×126 sheet only.
- FFmpeg encode used one gyan.dev Windows essentials build. Linux packages and a host install were not tested. An FFmpeg build without libwebp was not tested.
- `cwebp` / `ffmpeg` were absent from PATH; only the downloaded temp copies were executed.
- sejda `webp-imageio` and ImageMagick were not executed.
- Production memory of a 400×400 IBM Plex Mono sheet on the Spring process was not measured. The 2880×5040 sober encode used `TYPE_BYTE_GRAY` and a logical monospaced font.
- TwelveMonkeys writer order versus the JDK writer for JPEG/BMP/TIFF was observed only as the reader class that opened the written file.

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
- WebP writer SPI 3.15.3: https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-webp/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi
- JPEG writer SPI 3.15.3: https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-jpeg/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi
- BMP writer SPI 3.15.3: https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-bmp/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi
- TIFF writer SPI 3.15.3: https://raw.githubusercontent.com/haraldk/TwelveMonkeys/twelvemonkeys-3.15.3/imageio/imageio-tiff/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi
- Write WebP issue: https://github.com/haraldk/TwelveMonkeys/issues/659
- Maven `imageio-webp` 3.15.3: https://repo1.maven.org/maven2/com/twelvemonkeys/imageio/imageio-webp/3.15.3/
- POM `imageio-webp` 3.15.3: https://repo1.maven.org/maven2/com/twelvemonkeys/imageio/imageio-webp/3.15.3/imageio-webp-3.15.3.pom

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

### Fonts

- IBM Plex README: https://raw.githubusercontent.com/IBM/plex/master/README.md
- IBM Plex LICENSE: https://raw.githubusercontent.com/IBM/plex/master/LICENSE.txt
- IBM Design Language typeface: https://www.ibm.com/design/language/typography/typeface/
- SIL OFL FAQ: https://openfontlicense.org/ofl-faq/

### WebP and other encoders

- libwebp API: https://developers.google.com/speed/webp/docs/api
- `cwebp`: https://developers.google.com/speed/webp/docs/cwebp
- Precompiled utilities: https://developers.google.com/speed/webp/docs/precompiled
- Download page: https://developers.google.com/speed/webp/download
- Windows x64 zip: https://storage.googleapis.com/downloads.webmproject.org/releases/webp/libwebp-1.6.0-windows-x64.zip
- libwebp COPYING: https://chromium.googlesource.com/webm/libwebp/+/refs/heads/main/COPYING
- WebP lossless spec: https://developers.google.com/speed/webp/docs/webp_lossless_bitstream_specification
- FFmpeg codecs (`libwebp`): https://ffmpeg.org/ffmpeg-codecs.html
- FFmpeg all (`libwebp`): https://ffmpeg.org/ffmpeg-all.html#libwebp
- FFmpeg license: https://ffmpeg.org/legal.html
- FFmpeg download: https://ffmpeg.org/download.html
- gyan.dev Windows builds: https://www.gyan.dev/ffmpeg/builds/
- sejda webp-imageio Maven: https://central.sonatype.com/artifact/org.sejda.imageio/webp-imageio
- sejda README: https://raw.githubusercontent.com/sejda-pdf/webp-imageio/master/README.md
- NightMonkeys README: https://raw.githubusercontent.com/gotson/NightMonkeys/master/README.md
- sober-imageio-webp README, tag v1.0.0: https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/v1.0.0/README.md
- sober-imageio-webp README, master: https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/master/README.md
- sober writer SPI, tag v1.0.0: https://raw.githubusercontent.com/soberlemur/sober-imageio-webp/v1.0.0/src/main/resources/META-INF/services/javax.imageio.spi.ImageWriterSpi
- sober Maven listing: https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/
- sober Maven metadata: https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/maven-metadata.xml
- sober POM: https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/1.0.0/sober-imageio-webp-1.0.0.pom
- sober JAR SHA-256: https://repo1.maven.org/maven2/com/soberlemur/sober-imageio-webp/1.0.0/sober-imageio-webp-1.0.0.jar.sha256
- OWASP command injection: https://owasp.org/www-community/attacks/Command_Injection

### Project files

- `docs/reports/image-export-options.md`
- `docs/plans/2026-12-22-export-and-video-design.md`
- `docs/roadmap.md`
- `build.gradle.kts`
- `src/main/java/ivan/zelezinski/ascii/ConvertController.java`
- `src/main/java/ivan/zelezinski/ascii/ConvertResponse.java`
- `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`
- `src/main/java/ivan/zelezinski/ascii/ImageFormat.java`
- Frontend: `src/App.tsx`, `src/App.css`, `package.json`
