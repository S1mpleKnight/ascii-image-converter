# Verification: ASCII video options

Date: 22 December 2026.

This file re-checks the three implementation options in [ascii-video-options.md](ascii-video-options.md) against primary sources. The earlier report was left unchanged: this pass found no factual error that required rewriting it. Application code was not changed. Nothing was committed. Nothing below is legal advice.

Baseline from this repository: Java 25 toolchain, Spring Boot 4.2.1, `POST /api/convert` for still images, multipart file and request limits 50 MB, Tomcat swallow size 52 MB (`build.gradle.kts`, `src/main/resources/application.properties`). The current image handler loads the upload with `MultipartFile.getBytes()` (`ConvertController.java`). The user already chose FFmpeg CLI on 22 December 2026; ASCII stays in Java (`docs/plans/2026-12-22-export-and-video-design.md`). Open product questions remain: input containers, output codec, audio, duration.

A video codec encodes pixels. The current converter returns ASCII text, so every option still needs a raster of each ASCII frame before encode.

## Top 3 after re-check

| Rank | Option | Why it still ranks here |
| --- | --- | --- |
| 1 | FFmpeg CLI from Spring | Official manuals document frame extract and image-sequence encode. Demuxers cover MP4, MOV, MKV, and WebM. A child process keeps native decoder faults outside the JVM. |
| 2 | JavaCV / ByteDeco in-process | Same FFmpeg demuxers and encoders, packed as JNI JARs. Java 25 native-access warnings apply. A native crash can take down the Spring process. |
| 3 | JCodec pure Java | JAR-only path that can grab some H.264 MP4/MOV frames and write Baseline H.264 MP4. Published README coverage does not match the candidate container set. Maven Central still ships 0.2.5 from 2019. |

## Recommendation

Keep **FFmpeg CLI invoked from the Spring service**: save the upload, probe with `ffprobe`, extract frames, run the existing Java ASCII pipeline, rasterize glyphs, encode the PNG sequence.

Reasons confirmed on this pass:

1. The `ffmpeg` manual still shows extract (`ffmpeg -i foo.avi -r 1 -s WxH -f image2 foo-%03d.jpeg`) and assemble (`ffmpeg -f image2 -framerate 12 -i foo-%03d.jpeg -s WxH foo.avi`). FAQ 3.2 and 3.3 document the same `image2` paths.
2. Formats docs still name the `mov/mp4/3gp` demuxer (extensions include `mov`, `mp4`) and the `matroska` demuxer (“Matroska / WebM demuxer”).
3. JDK 25 ImageIO still lists only BMP, GIF, JPEG, PNG, TIFF, and WBMP. TwelveMonkeys still lists still-image plugins. Neither is a video decoder.
4. JavaCV remains the in-process runner-up if a separate `ffmpeg` binary is later rejected. JCodec remains third unless the first video version accepts only H.264 in MP4/MOV.

Suggested first encode target, still a product decision: MP4 with a high-quality H.264 setting so glyph edges survive. Documented encoder routes are `libx264` / `libx264rgb` (GPL `libx264`, `--enable-libx264`) or `libopenh264` (`--enable-libopenh264`). VP9 in WebM (`libvpx`, `--enable-libvpx`) is the documented patent-friendlier playback alternative. FFV1 is a native FFmpeg encoder and a poor browser-download default. Audio for a first version can be dropped with `-an`.

On this research machine, `ffmpeg` and `ffprobe` were not on `PATH`. Stage 1 therefore still needs an install note for Windows and Linux. FFmpeg.org ships source; Windows executables listed there are third-party builds (gyan.dev, BtbN). Codec coverage of the binary the project actually installs must be checked with that binary.

## Shared constraints

### JDK ImageIO and JavaFX are not the video pipeline

JDK 25 `javax.imageio` package summary: standard plugins read and write BMP, GIF, JPEG, PNG, TIFF, and WBMP. TwelveMonkeys format table: still images, including WebP read and no WebP write. JavaFX 25 `javafx.scene.media` describes playback (`Media`, `MediaPlayer`, `MediaView`). Supported video encodings in that table are H.264/AVC and H.265/HEVC; supported audiovisual containers include MP4. WebM and MKV are absent. There is no frame-extract or encode API in that package summary.

### 100 MB multipart in Spring Boot 4.2.1

Spring Boot 4.2.1 how-to “Handling Multipart File Uploads”: default maximum is 1 MB per file and 10 MB of file data in a single request. Override with `MultipartProperties`, for example `spring.servlet.multipart.max-file-size`. Unlimited files use `-1`.

Spring Boot 4.2.1 application properties:

| Property | Default |
| --- | --- |
| `spring.servlet.multipart.max-file-size` | `1MB` |
| `spring.servlet.multipart.max-request-size` | `10MB` |
| `spring.servlet.multipart.file-size-threshold` | `0B` |
| `server.tomcat.max-swallow-size` | `2MB` |
| `server.tomcat.connection-timeout` | (empty in the table; container default applies) |

`MultipartProperties` (Spring Boot 4.2.0 API page fetched on this date) feeds a servlet `MultipartConfigElement`. Documented properties are global to that servlet config. There is no documented per-endpoint `max-file-size`. To keep images at 50 MB while accepting 100 MB video, raise the servlet ceiling to at least 100 MB and enforce 50 MB in the image handler. The design draft leaves the exact mechanism to the implementer; the invariant is 50 MB for images and 100 MB for video.

Spring `DataSize` uses binary megabytes: `1MB` = 1,048,576 bytes, so `100MB` = 104,857,600 bytes. A 100 MB request also needs `max-request-size` at least that large, plus multipart overhead if the form carries extra fields.

Tomcat 11 `maxSwallowSize`: default 2,097,152 bytes. After an aborted upload, Tomcat must swallow the rest of the body or the client may not see the error. The current service already raised swallow size to 52 MB for the 50 MB image limit. A 100 MB video ceiling needs swallow size above the new request limit.

`file-size-threshold` default `0B` already writes uploads to disk. `MultipartFile.transferTo(File)` can move or copy that temporary file. `getBytes()` returns the contents as a `byte[]`. The current image controller uses `getBytes()`. A 100 MB video should be transferred to a task temp file.

Tomcat 11 `connectionTimeout`: default 60,000 ms; the standard `server.xml` that ships with Tomcat sets 20,000 ms. Unless `disableUploadTimeout` is `false`, this timeout is also used when reading the request body. `disableUploadTimeout` defaults to `true`. Spring Boot 4.2.1 documents `server.tomcat.connection-timeout` with an empty default, so the embedded container value applies unless the project sets it. Whether a slow 100 MB upload on this service would hit that timeout was not measured.

`spring.mvc.async.request-timeout` defaults to the container timeout. `Callable` / `DeferredResult` still keep one HTTP response open until work finishes. A 100 MB file can be a short high-bitrate clip or a long low-bitrate clip. Until roadmap item 3, a duration or frame-count cap is still required. FFmpeg `-t` can limit read or write duration. `ffprobe` can read container format and streams before decode. Browser and reverse-proxy idle timeouts were not verified on a primary vendor page.

## Option A: FFmpeg CLI from Spring

**Decode.** Save the multipart file. Run `ffprobe` to read container, codecs, duration, frame size, and frame rate. Run `ffmpeg` to write a numbered PNG sequence. The `image2` muxer writes video frames to image files. `-frames:v`, `-t`, and `-ss` limit extraction. Each PNG then goes through the existing ImageIO / TwelveMonkeys + ASCII pipeline, then a glyph raster.

**Encode.** The `image2` demuxer requires every image in the sequence to share size, pixel format, and format. Use the source frame rate, or a documented output fps, in place of the manual’s example `12`.

**Input containers.** FFmpeg formats: `mov/mp4/3gp` demuxer for QuickTime and ISO BMFF; `matroska` demuxer for Matroska and WebM. WebM Project FAQ: WebM is VP8 or VP9 video with Vorbis or Opus audio; structure based on Matroska. ISO/IEC 14496-12:2026 is the current published ISO base media file format (edition 8, published 2026-04-22). The paid ISO text was not opened.

**Codecs.** Trunk `allcodecs.c` lists `ff_h264_decoder`, `ff_hevc_decoder`, `ff_vp9_decoder`, `ff_png_encoder`, `ff_ffv1_encoder`, `ff_libx264_encoder`, `ff_libx264rgb_encoder`, `ff_libopenh264_encoder`, `ff_libvpx_vp9_encoder`, and hardware H.264 encoders such as `ff_h264_nvenc_encoder` and `ff_h264_mf_encoder`. `libavcodec/h264dec.c` on the FFmpeg GitHub mirror defines `ff_h264_decoder` as the H.264 / AVC decoder. There is no `ff_h264_encoder` software symbol in the fetched `allcodecs.c` list. Software H.264 encode is an external library wrapper. Exact coverage depends on the installed binary (`ffmpeg -decoders` / `-encoders`).

**License.** FFmpeg legal page: LGPL 2.1 or later; optional GPL parts make the whole GPL. LICENSE: combining `libx264` or `libx265` requires `--enable-gpl`. Legal checklist item 18: do not use GPL libraries (notably `libx264`) if the LGPL checklist is the goal. Invoking a separate `ffmpeg` executable is a different act from linking `libavcodec` into the JVM; distributing that executable still requires complying with the license of that build. Patent mini-FAQ: FFmpeg developers are not lawyers; H.264 and MPEG-4 specs warn that patents may apply.

**Patents (owner pages, not a legal opinion).** Via LA AVC: decoder, encoder, or a product with one of each counts as a unit; first 100,000 units $0.00; units 100,001 to 5,000,000 $0.20; separate streaming fees exist. OpenH264 FAQ: Cisco covers MPEG LA AVC royalties only for Cisco’s binary module, downloaded at install time, under stated conditions; building from OpenH264 source leaves patent fees with the distributor. x264 is GPL, with a commercial license from VideoLAN. Via LA AAC: first 500,000 units $0.98; fees apply to encoder/decoder products; the FAQ says no patent license fees are due for distributing AAC bit-streams. FFmpeg codecs: native AAC encoder is the default AAC encoder. WebM FAQ: anyone may use VP8/VP9 for no charge; Google states it has no plans to change VP9/AV1 use because of Sisvel’s pools. Access Advance HEVC page fetched on this date showed rate graphics, not a usable fee table.

**Java 25 process API.** JDK 25 `ProcessBuilder` creates operating system processes. That is enough to run `ffmpeg` / `ffprobe` without a wrapper library.

**100 MB.** Same global multipart ceiling as every other option. Write the part with `transferTo`; do not call `getBytes()` for a 100 MB video.

## Option B: JavaCV / ByteDeco in-process

**API.** JavaCV 1.5.14 API: `FFmpegFrameGrabber` extends `FrameGrabber`, with `start()`, `grab()`, `grabImage()`, `getLengthInTime()`, `getFrameRate()`. `FFmpegFrameRecorder` writes frames with `start()`, `record(Frame)`, `stop()`, and exposes audio and video codec fields. JavaCV README: helper classes over JavaCPP Presets for FFmpeg; convert frames toward Java 2D with the documented converters. JavaCPP FFmpeg preset README shows the lower-level path: `avformat_open_input`, find video stream, `avcodec_find_decoder`, `avcodec_send_packet` / `avcodec_receive_frame`, `sws_scale` to RGB.

**Versions.** GitHub releases: 1.5.14 on 10 August 2026, upgrading to FFmpeg 8.1.2; 1.5.13 on 22 February 2026. `repo1.maven.org` metadata: `org.bytedeco:javacv` and `javacv-platform` latest 1.5.14 (`lastUpdated` 20260810075519 / 20260810075734); `ffmpeg-platform` and `ffmpeg-platform-gpl` latest `8.1.2-1.5.14`. JavaCV README still documents `javacv-platform` 1.5.14 and sample artifact `ffmpeg-platform-gpl` `8.1.2-1.5.14`. JavaCPP FFmpeg preset README on `master` currently names FFmpeg 9.0.2 and snapshot artifacts `9.0.2-1.5.15-SNAPSHOT`. Released FFmpeg on ffmpeg.org on this date: 9.1 (2026-11-20) and 9.0.3 (2026-11-28). The download page also lists later point releases on older branches, including 8.1.4 (2026-11-30). The preset can lag the newest FFmpeg point release.

`search.maven.org` Solr and the `central.sonatype.com` HTML page for `org.bytedeco:javacv` still reported latest 1.5.11 on this date. Those two indexes lagged `repo1.maven.org`. This verification uses the repository metadata.

**Build flags (new on this pass).** JavaCPP Presets `ffmpeg/cppbuild.sh` on `master`:

- Default `ENABLE` includes `--enable-version3`, `--enable-openssl`, `--enable-libopenh264`, `--enable-libvpx`, `--enable-libwebp`, `--enable-libmp3lame`, and other libraries.
- When `"$EXTENSION" == *gpl`, the script adds `--enable-gpl --enable-version3 --enable-libx264 --enable-libx265`.
- `ffmpeg/pom.xml` on `master` sets `javacpp.platform.extension` to `-gpl` for the `ffmpeg-gpl` module.

So the published `ffmpeg-platform` artifact is the non-`gpl` extension build, and `ffmpeg-platform-gpl` is the GPL / x264 / x265 build. The default preset already enables OpenH264 and libvpx, so H.264 or VP9 encode does not require the GPL artifact. Whether a given published 8.1.2-1.5.14 JAR matches this `master` script was not confirmed by unpacking the JAR.

**OpenSSL note.** The same `cppbuild.sh` downloads OpenSSL 3.5.7 and passes `--enable-openssl`. OpenSSL’s license page: 3.0 and later use Apache License 2.0. FFmpeg LICENSE still lists OpenSSL under incompatible libraries that need `--enable-nonfree` and make the binary unredistributable, and also says Apache 2.0 libraries need `--enable-version3`. The fetched `cppbuild.sh` does not show `--enable-nonfree`. Redistribution status of the published JavaCV FFmpeg JARs under FFmpeg’s current LICENSE wording is therefore **unverified**.

**License.** JavaCV `LICENSE.txt`: Apache License 2.0 or GPL v2+ with Classpath exception. Bundled FFmpeg remains under the license of that preset build. Shipping `ffmpeg-platform-gpl` pulls GPL FFmpeg, x264, and x265 into the process. H.264 / AAC / HEVC patent notes are unchanged.

**Java 25 / native risk.** JavaCV README: Java SE 8 or newer; 32-bit and 64-bit modules must not mix. Java 25 sits inside “Java SE 8 or newer.” This project did not run JavaCV on Java 25. JDK 25 `java` man page: `--illegal-native-access=warn` is the default for the current JDK and will change; `deny` will become the default. JDK 25 restricted-methods page: `warn` is the default in JDK 24 and later. JEP 472: calling native code can crash the JVM; enable native access with `--enable-native-access=ALL-UNNAMED` or a module list. JavaCV loads JNI libraries, so `bootRun` and production start need that flag if warnings or a future deny default matter. A crash in `libavcodec` can take down the Spring JVM.

**100 MB.** Same servlet multipart rules. In-process decode avoids per-frame process spawn. ASCII conversion still dominates wall-clock time.

**Fit.** Second choice if the deployment target cannot install FFmpeg, or if later work needs in-process filters. The user already chose CLI.

## Option C: JCodec pure Java

**Published surface.** README: H.264 Main decoder; H.264 Baseline encoder; VP8 decoder I frames only; VP8 encoder I frames only; MPEG-1/2 decoder; Apple ProRes; JPEG; PNG; DivX/Xvid. Audio: SMPTE 302M decoder; AAC decoder (JAAD); RAW PCM. Formats: MP4 (MOV) demuxer/muxer; MKV (Matroska) demuxer/muxer; MPEG PS/TS; WAV; MP3 demuxer; ADTS; DPX parser. WebM is not named. HEVC, VP9, and AV1 are absent. Sample comments: single-frame and sequence grab “supports only AVC, H.264 in MP4, ISO BMF, Quicktime container.” Encode samples: `AWTSequenceEncoder` / `SequenceEncoder.createWithFps` write MP4 from `BufferedImage` or PNG files. README: decode typically an order of magnitude slower than native FFmpeg; H.264 encode quality/bitrate “so much worse” than x264. Future work still lists CABAC, rate control, and an AAC encoder. README: “There is virtually no documentation right now.” Getting started still names 0.2.5, with 0.2.6-SNAPSHOT as a local build.

**Maven and git.** `repo1.maven.org`: `org.jcodec:jcodec` and `jcodec-javase` latest 0.2.5, `lastUpdated` 20190616054600 / 20190616054624. `search.maven.org` Solr agrees: latestVersion 0.2.5, timestamp 1560662990000. GitHub Releases lists 0.2.3 and older, not 0.2.5. Default-branch commits continue sparsely; latest fetched commit date is 14 May 2025. 2021 commits mention MKV frame grabs and partial VP8 interframes. Those commits are not what Maven Central publishes as 0.2.5.

**License.** `LICENSE` file: BSD-style redistribution terms, copyright 2008-2019 JCodecProject. README: “Free software distributed under FreeBSD License.” H.264 decode/encode still sits under AVC patents.

**Java 25.** Pure JARs; no JNI native-access flag. This project did not run JCodec 0.2.5 on Java 25.

**100 MB.** Same servlet ceiling. Speed and format gaps remain the product risk.

**Fit.** Third option, only if inputs shrink to MP4/MOV with H.264. That set is smaller than the design draft’s candidate list MP4, WebM, MOV, MKV.

## What this pass added beyond the earlier report

- JavaCPP `ffmpeg/cppbuild.sh` default vs `gpl` configure lines, including OpenH264 and libvpx on the default preset, and x264/x265 only on the `gpl` extension.
- OpenSSL 3.5.7 in that preset, Apache 2.0 on OpenSSL’s license page, and FFmpeg LICENSE still describing OpenSSL as `--enable-nonfree`.
- `repo1.maven.org` as the Maven source of truth after Solr / Central HTML lagged at JavaCV 1.5.11.
- Tomcat `connectionTimeout` applies to reading the request body while `disableUploadTimeout` stays at its default `true`.
- `MultipartFile.transferTo` vs `getBytes()` for a 100 MB video, given the current image controller uses `getBytes()`.
- `ffmpeg` / `ffprobe` were not on `PATH` in this research shell.
- Native H.264 decoder confirmed from `libavcodec/h264dec.c` on the FFmpeg GitHub mirror after the earlier svn doxygen URL returned HTTP 500.

## Open product decisions this verification does not close

These remain for the user, as in the design draft:

1. Input containers for the first video version. Evidence still supports starting with MP4 and MOV (H.264) and adding WebM and MKV once an `ffprobe` allow-list exists.
2. Output container and codec. Evidence still supports MP4 for playback, with VP9/WebM as the patent-friendlier alternative. Choice of `libx264` vs `libopenh264` vs VP9 is also a license choice for the FFmpeg build the project distributes.
3. Audio: drop (`-an`) vs copy (`-c:a copy`) vs AAC re-encode.
4. Duration, frame-count, and resolution caps for the synchronous window before roadmap item 3.
5. Which FFmpeg build (LGPL vs GPL / `libx264`) the project is willing to install beside the API.

## Sources that could not be fully verified

- JavaCV 1.5.14 on Java 25 was not executed.
- JCodec 0.2.5 on Java 25 was not executed.
- Published JavaCV `8.1.2-1.5.14` JARs were not unpacked to confirm they match the `master` `cppbuild.sh` flags.
- Redistribution of those JARs under FFmpeg LICENSE’s OpenSSL / `--enable-nonfree` wording was not settled.
- `ffmpeg` / `ffprobe` were not installed on this machine, so local decoder/encoder lists were not read.
- Whether a given third-party Windows FFmpeg build enables `libx264`, `libopenh264`, `libvpx`, and native HEVC decode must be checked on the binary the project installs.
- ISO/IEC 14496-12 full standard text is paywalled. Only the ISO catalog abstract and FFmpeg’s ISOBMFF demuxer notes were read.
- Access Advance HEVC page fetched, but the useful content was a rate graphic; HEVC fee details are unverified.
- Browser `<video>` support matrices for FFV1/MKV and VP9/WebM were not taken from a single primary browser vendor table.
- Reverse-proxy and browser idle timeouts for a multi-minute synchronous convert were not verified.
- Slow 100 MB upload against Tomcat / Spring Boot connection timeout was not measured.
- `https://svn.ffmpeg.org/doxygen/7.0/libavcodec_2h264dec_8c_source.html` returned HTTP 500. Decoder identity was taken from GitHub raw `h264dec.c` and trunk `allcodecs.c`.
- GitHub HTML for FFmpeg `h264dec.c` returned an empty source block; the raw URL was used.
- Via LA, OpenH264, WebM, AOMedia, and Access Advance pages are owner statements, not a legal opinion for this repository.
- `search.maven.org` and `central.sonatype.com` JavaCV listings were stale relative to `repo1.maven.org`.

## Sources

Checked 22 December 2026.

### FFmpeg

- License and legal considerations: https://ffmpeg.org/legal.html
- LICENSE: https://ffmpeg.org/doxygen/trunk/md_LICENSE.html
- `ffmpeg` manual: https://ffmpeg.org/ffmpeg.html
- Formats (`image2`, `matroska`/WebM, `mov/mp4/3gp`): https://ffmpeg.org/ffmpeg-formats.html
- Codecs (`libx264`, `libvpx`, `ffv1`, `libopenh264`, native AAC): https://ffmpeg.org/ffmpeg-codecs.html
- FAQ 3.2 / 3.3: https://ffmpeg.org/faq.html
- `ffprobe`: https://ffmpeg.org/ffprobe.html
- Download / releases 9.1, 9.0.3, 8.1.4: https://ffmpeg.org/download.html
- `allcodecs.c`: https://www.ffmpeg.org/doxygen/trunk/allcodecs_8c.html
- Native H.264 decoder source: https://raw.githubusercontent.com/FFmpeg/FFmpeg/master/libavcodec/h264dec.c

### Java / ImageIO / JavaFX / JNI

- JDK 25 `javax.imageio` standard plugins: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/package-summary.html
- JDK 25 `ProcessBuilder`: https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/ProcessBuilder.html
- JDK 25 `java` native access: https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html
- JDK 25 restricted methods: https://docs.oracle.com/en/java/javase/25/core/restricted-methods.html
- JEP 472: https://openjdk.org/jeps/472
- JavaFX 25 media types: https://docs.oracle.com/en/java/java-components/javafx/25/docs/javafx.media/javafx/scene/media/package-summary.html
- TwelveMonkeys formats: https://haraldk.github.io/TwelveMonkeys/

### Spring / Tomcat

- Spring Boot 4.2.1 MVC how-to, multipart: https://docs.spring.io/spring-boot/4.2.1/how-to/spring-mvc.html
- Spring Boot 4.2.1 application properties: https://docs.spring.io/spring-boot/4.2.1/appendix/application-properties/index.html
- `MultipartProperties` 4.2.0: https://docs.spring.io/spring-boot/api/java/org/springframework/boot/servlet/autoconfigure/MultipartProperties.html
- Spring `DataSize`: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/util/unit/DataSize.html
- Spring `MultipartFile`: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/multipart/MultipartFile.html
- Spring MVC async requests: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html
- Tomcat 11 HTTP connector: https://tomcat.apache.org/tomcat-11.0-doc/config/http.html

### JavaCV / JCodec

- JavaCV README: https://raw.githubusercontent.com/bytedeco/javacv/master/README.md
- JavaCV LICENSE: https://raw.githubusercontent.com/bytedeco/javacv/master/LICENSE.txt
- JavaCV releases: https://github.com/bytedeco/javacv/releases
- JavaCV 1.5.14 `FFmpegFrameGrabber`: https://bytedeco.org/javacv/apidocs/org/bytedeco/javacv/FFmpegFrameGrabber.html
- JavaCV 1.5.14 `FFmpegFrameRecorder`: https://bytedeco.org/javacv/apidocs/org/bytedeco/javacv/FFmpegFrameRecorder.html
- JavaCPP Presets README: https://raw.githubusercontent.com/bytedeco/javacpp-presets/master/README.md
- JavaCPP FFmpeg preset README: https://raw.githubusercontent.com/bytedeco/javacpp-presets/master/ffmpeg/README.md
- JavaCPP FFmpeg `cppbuild.sh`: https://raw.githubusercontent.com/bytedeco/javacpp-presets/master/ffmpeg/cppbuild.sh
- JavaCPP FFmpeg `pom.xml`: https://raw.githubusercontent.com/bytedeco/javacpp-presets/master/ffmpeg/pom.xml
- Maven repository metadata, JavaCV 1.5.14: https://repo1.maven.org/maven2/org/bytedeco/javacv/maven-metadata.xml
- Maven repository metadata, `ffmpeg-platform` 8.1.2-1.5.14: https://repo1.maven.org/maven2/org/bytedeco/ffmpeg-platform/maven-metadata.xml
- Maven repository metadata, `ffmpeg-platform-gpl` 8.1.2-1.5.14: https://repo1.maven.org/maven2/org/bytedeco/ffmpeg-platform-gpl/maven-metadata.xml
- JCodec README: https://raw.githubusercontent.com/jcodec/jcodec/master/README.md
- JCodec LICENSE: https://raw.githubusercontent.com/jcodec/jcodec/master/LICENSE
- JCodec GitHub releases: https://github.com/jcodec/jcodec/releases
- JCodec commits: https://github.com/jcodec/jcodec/commits/master
- Maven repository metadata, JCodec 0.2.5: https://repo1.maven.org/maven2/org/jcodec/jcodec/maven-metadata.xml
- Maven repository metadata, `jcodec-javase` 0.2.5: https://repo1.maven.org/maven2/org/jcodec/jcodec-javase/maven-metadata.xml

### Containers, codecs, patents

- ISO/IEC 14496-12:2026 catalog: https://www.iso.org/standard/85596.html
- WebM FAQ: https://www.webmproject.org/about/faq/
- OpenSSL license: https://www.openssl.org/source/license.html
- Via LA AVC/H.264: https://www.via-la.com/licensing-2/avc-h-264/
- Via LA AAC: https://www.via-la.com/licensing-2/aac/
- x264 GPL: https://www.videolan.org/developers/x264.html
- OpenH264 FAQ: https://www.openh264.org/faq.html
- Access Advance HEVC pool page: https://accessadvance.com/hevc-advance-patent-pool/
- AOMedia Patent License 1.0: https://aomedia.org/license/patent-license/

### Project files

- `docs/reports/ascii-video-options.md`
- `docs/plans/2026-12-22-export-and-video-design.md`
- `docs/roadmap.md`
- `build.gradle.kts`
- `src/main/resources/application.properties`
- `src/main/java/ivan/zelezinski/ascii/ConvertController.java`
