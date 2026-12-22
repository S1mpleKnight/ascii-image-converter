# Report: options for ASCII video from an uploaded clip

Date: 22 December 2026.

Task: compare real ways to take an uploaded video (ceiling 100 MB), run each frame through the existing image-to-ASCII pipeline, and assemble an output video. Image upload stays 50 MB. Application code was not changed. Async processing (queue, Kafka, gateway) remains roadmap item 3, after this video step.

This report uses primary sources: FFmpeg manuals and license pages, JDK 25 / JavaFX 25 Javadoc, Spring Boot 4.2.1 docs, library READMEs and LICENSE files, W3C WebCodecs, ISO catalog pages, and patent-pool owner pages. If a page could not be fetched, that is stated. Nothing below is legal advice.

Current stack used as the baseline:

- Backend: Java 25, Spring Boot 4.2.1, `POST /api/convert` synchronous multipart, ImageIO + TwelveMonkeys, ASCII as monochrome text. `application.properties` currently sets `spring.servlet.multipart.max-file-size=50MB`, `max-request-size=50MB`, `server.tomcat.max-swallow-size=52MB`.
- Frontend: React 19 + Vite, images only.
- Roadmap: stage 1 storage is ephemeral; frames and the assembled video live only for the task. Input containers are not decided; candidates are MP4, WebM, MOV, MKV. Output container, audio, duration limit, and ephemeral layout are open. Color/glyph PNG export is later.

A video codec encodes pixels. The current converter returns ASCII text. Any option below therefore needs a raster of each ASCII frame (drawn glyphs, or a later PNG export path) before encode. That raster step is new work for this project, independent of the decoder.

## Recommendation

**Pick FFmpeg CLI invoked from the Spring service** (decode to a PNG sequence, convert each PNG with the existing Java pipeline, rasterize ASCII, encode the PNG sequence).

Reasons:

1. Official FFmpeg docs show both halves of the job: extract frames with the `image2` muxer, and build a movie from a numbered image sequence with the `image2` demuxer.
2. Official FFmpeg format docs list demuxers for `mov/mp4/3gp` (covers MP4 and MOV) and `matroska` (covers MKV and WebM). That matches the four candidate input containers without a second media stack.
3. A separate process isolates native decoder crashes from the JVM. JavaCV uses the same FFmpeg libraries in-process through JNI.
4. `ffprobe` can reject unsupported containers, codecs, duration, and frame size before the expensive ASCII loop.
5. Spring Boot already accepts multipart files; 100 MB is a property change plus an application-level 50 MB check for images, because servlet multipart limits are global.
6. JavaCV is the in-process runner-up if shipping an `ffmpeg` binary is later rejected. JCodec is pure Java but its published README does not cover the candidate format set, and Maven Central’s latest artifact is 0.2.5 from 2019.

Stage 1 should still cap duration or frame count. A 100 MB file can be a short high-bitrate clip or a long low-bitrate clip. Async is item 3; one HTTP request can finish only a bounded clip.

Suggested first encode target, still open for a product decision: **MP4 + H.264**, because browsers and JavaFX 25 already play that combination. Prefer a high-quality or lossless H.264 setting so glyph edges survive. If the project wants to avoid H.264 encode patents and GPL `libx264`, the documented alternatives are Cisco OpenH264 (binary patent grant with conditions) or VP9 in WebM (`libvpx`, WebM Project no-charge license). FFV1 in Matroska is a lossless archive codec, not a browser playback default.

Audio for the first version: **drop** (`-an`). Stream copy (`-c:a copy`) is documented and cheap, but only when the output container accepts the source audio codec. Re-encoding AAC brings Via LA’s AAC patent license into scope.

## Shared constraints for every server-side option

### JDK ImageIO cannot read video

JDK 25 `javax.imageio` lists standard plugins for BMP, GIF, JPEG, PNG, TIFF, and WBMP only. There is no MP4, WebM, MOV, or MKV reader in that table. TwelveMonkeys adds still-image plugins (including WebP and TIFF); its format table has no video container. ImageIO stays the still-image path after a frame has already been decoded to PNG or `BufferedImage`.

JavaFX 25 `javafx.scene.media` can play MP4 with H.264 or H.265 plus AAC. The package summary describes playback (`Media`, `MediaPlayer`, `MediaView`), not a frame-extraction or encode API, and it does not list WebM or MKV. JavaFX is not a conversion pipeline for this task.

### 100 MB upload in Spring Boot

Spring Boot 4.2.1 how-to “Handling Multipart File Uploads”: default maximum is **1 MB per file** and **10 MB of file data in a single request**. Override with `MultipartProperties`, for example `spring.servlet.multipart.max-file-size`. Unlimited files use `-1`.

Spring Boot common application properties:

| Property | Default |
| --- | --- |
| `spring.servlet.multipart.max-file-size` | `1MB` |
| `spring.servlet.multipart.max-request-size` | `10MB` |
| `spring.servlet.multipart.file-size-threshold` | `0B` (write to disk immediately) |
| `server.tomcat.max-swallow-size` | `2MB` |

`MultipartProperties` (Spring Boot 4.2.0 API) feeds a servlet `MultipartConfigElement`. The documented properties are global to that servlet config. There is no documented per-endpoint `max-file-size`. To keep the image limit at 50 MB while accepting 100 MB video, raise the servlet ceiling to at least 100 MB and enforce 50 MB in the image handler.

Spring `DataSize` uses binary megabytes: `1MB` = 1,048,576 bytes, so `100MB` = 104,857,600 bytes.

Tomcat 11 `maxSwallowSize` defaults to 2,097,152 bytes. After an aborted upload, Tomcat must swallow the rest of the body or the client may not see the error response. The current service already raised swallow size to 52 MB for the 50 MB image limit. A 100 MB video ceiling needs swallow size above the new request limit (same pattern as today’s 52 MB).

`spring.servlet.multipart.file-size-threshold` default `0B` already spills uploads to disk, which is the right default for 100 MB. Stage 1 can keep the uploaded file, extracted frames, and output video in a task temp directory and delete them when the request ends.

### Can one HTTP request finish a clip?

Today `POST /api/convert` is synchronous. Spring MVC can return `Callable` / `DeferredResult`, but that still keeps one HTTP response open until work finishes. `spring.mvc.async.request-timeout` defaults to the container timeout.

A 100 MB upload does not imply a short duration. Frame count is duration × frame rate. Each frame still needs decode, ASCII, raster, and later encode. Roadmap item 3 exists because a clip is longer than one HTTP request. Until async lands, item 2 needs a duration or frame-count cap, process timeouts, and cleanup. Browser and reverse-proxy idle timeouts were not verified on a primary vendor page for this report.

FFmpeg `-t` can stop reading or writing after a duration. `ffprobe` can read container duration before decode.

## Comparison table

| Criterion | 1. FFmpeg CLI from Spring | 2. JavaCV / ByteDeco in-process FFmpeg | 3. JCodec pure Java |
| --- | --- | --- | --- |
| Decode path | `ffmpeg` / `ffprobe` process; `image2` writes PNG/JPEG frames | `FFmpegFrameGrabber` or JavaCPP `avformat`/`avcodec` | `FrameGrab` / demuxer + Java decoder |
| Encode path | `image2` reads ASCII-frame PNGs; mux to MP4/WebM/MKV | `FFmpegFrameRecorder` | `AWTSequenceEncoder` / `SequenceEncoder` to MP4 |
| Input containers realistically | MP4, MOV, MKV, WebM, plus many others FFmpeg demuxes | Same FFmpeg demuxers, depending on the native preset build | README: MP4/MOV demux/mux, MKV demux/mux. WebM is not named. Sample grab API comments say AVC in MP4 / ISO BMF / QuickTime |
| Input codecs realistically | Whatever the chosen FFmpeg build enables (native H.264/HEVC/VP8/VP9/AV1 decode is typical) | Same as the bundled FFmpeg preset | README: H.264 Main decode; VP8 I-frames only; MPEG-1/2; ProRes; no HEVC; no VP9; no AV1 |
| Output that fits ASCII frames | MP4+H.264 (playable), WebM+VP9, or FFV1/MKV lossless. Raise quality; default lossy settings smear glyphs | Same encoder set as the preset (`ffmpeg-platform` vs `ffmpeg-platform-gpl`) | README: H.264 Baseline encode; quality “so much worse” than x264; VP8 I-frame encoder |
| 100 MB in Spring | Same global multipart ceiling | Same | Same |
| One HTTP request | Only with a duration/frame cap | Same | Same, and slower (README: decode typically an order of magnitude slower than FFmpeg) |
| Audio | `-an` drop, or `-c:a copy`, or re-encode | Grabber/recorder audio tracks | AAC decode via JAAD; no AAC encoder in README (“Future”: AAC encoder) |
| License | FFmpeg LGPL 2.1+; GPL if `--enable-gpl` or `libx264`/`libx265`. H.264/AAC/HEVC patents separate | JavaCV Apache 2.0 or GPL-2.0 with Classpath exception; native FFmpeg license still applies. Presets publish `ffmpeg-platform` and `ffmpeg-platform-gpl` | FreeBSD license |
| Ops cost | Native `ffmpeg`/`ffprobe` on PATH or beside the app; Windows/Linux builds | JNI JARs per OS/arch; JDK 25 warns on native access unless `--enable-native-access` | Pure JARs; no native binary |
| What this project adds | Process runner, temp dirs, ffprobe allow-list, ASCII raster, encode, 100 MB + 50 MB split, duration cap, download of video | Gradle JavaCV/FFmpeg presets, native-access flag, frame grab/record loop, same raster/encode product work | Dependency, format allow-list limited to what JCodec actually decodes, slower pipeline, weak WebM story |
| Fit for this repo | Best | Second | Third, only if inputs shrink to MP4/H.264 |

## Top 3

### 1. FFmpeg CLI invoked from the Spring service

**Decode path.** Save the multipart file to a task temp directory. Run `ffprobe` to read container, codecs, duration, frame size, and frame rate. Run `ffmpeg` to write a numbered image sequence. Official `ffmpeg` manual:

```text
ffmpeg -i foo.avi -r 1 -s WxH -f image2 foo-%03d.jpeg
```

That example extracts one frame per second. For every frame, omit the `-r 1` reduction and write PNG (`foo-%03d.png`). The `image2` muxer writes video frames to image files. `-frames:v`, `-t`, and `-ss` limit how much is extracted. Each PNG then goes through the existing ImageIO/TwelveMonkeys + ASCII pipeline. Because the current API returns text, the service must draw that text to a raster before encode.

**Encode path.** Official manual:

```text
ffmpeg -f image2 -framerate 12 -i foo-%03d.jpeg -s WxH foo.avi
```

FAQ 3.2 shows the same `image2` sequence input for any image format FFmpeg reads. The `image2` demuxer requires every image in the sequence to share size, pixel format, and format. Use the source frame rate (or a documented output fps) instead of the manual’s example `12`.

**Input containers/codecs.** FFmpeg formats docs:

- `mov/mp4/3gp` demuxer: QuickTime and ISO BMFF; extensions include `mov`, `mp4`. ISO/IEC 14496-12:2026 is the current published ISO base media file format (edition 8, April 2026). The paid ISO text was not opened; FFmpeg’s demuxer page is the operational source.
- `matroska` demuxer: “Matroska / WebM demuxer.”
- WebM Project FAQ: WebM is VP8 or VP9 video with Vorbis or Opus audio; structure based on Matroska. A `.webm` file is a constrained Matroska file. `.mkv` may carry other codecs.

A default FFmpeg build enables native decoders. The H.264 decoder is native (`ff_h264_decoder` in `libavcodec`). Exact codec coverage depends on the binary the project installs. Probe with `ffmpeg -decoders` / `ffprobe` on that binary; do not assume a random Windows build.

**Output container/codec for ASCII frames.** ASCII frames are large flat regions plus sharp glyph edges. Lossy defaults smear those edges. Practical choices documented by FFmpeg and codec owners:

- **MP4 + H.264.** Playable in browsers and in JavaFX 25 (H.264/AVC + AAC in MP4). FFmpeg documents `libx264` / `libx264rgb` (needs `--enable-libx264`) and `libopenh264` (needs `--enable-libopenh264`). There is no native software H.264 encoder in the `allcodecs.c` list fetched from FFmpeg doxygen: software encode is `libx264` or `libopenh264`; other H.264 encoders are hardware wrappers (`h264_nvenc`, `h264_qsv`, `h264_mf`, …). `libx264` documents lossless mode. `libx264rgb` accepts packed RGB, which matches drawn glyphs better than 4:2:0 chroma subsample.
- **WebM + VP9.** FFmpeg `libvpx` / `libvpx-vp9`, needs `--enable-libvpx`. WebM muxer is the Matroska muxer with WebM constraints. WebM Project: VP8/VP9 “anyone may use for no charge,” with a patent grant from Google; Sisvel has advertised a VP9/AV1 pool, and Google says it will not change VP9/AV1 use because of that.
- **MKV + FFV1.** Native FFmpeg FFV1 encoder. Lossless, good for glyphs, weak as a download that a browser `<video>` tag will play. Not verified here against a browser support table.

HEVC/`libx265` is a poor first output: GPL `libx265`, Access Advance patent pool. The Access Advance page fetched on this date showed rate graphics, not a usable fee table; HEVC encode licensing is therefore **unverified in detail**.

**100 MB in Spring.** Raise `max-file-size` and `max-request-size` to `100MB` (or slightly higher for multipart overhead). Keep image rejection at 50 MB in application code. Raise `server.tomcat.max-swallow-size` above the new request ceiling. Write the part to the task temp directory; do not call `MultipartFile.getBytes()` for a 100 MB video (the current image controller loads the whole image into a `byte[]`).

**One HTTP request.** Feasible only for a short, capped clip on localhost. A long 100 MB clip will occupy a request thread for decode + N ASCII conversions + encode. Virtual threads are already enabled (`spring.threads.virtual.enabled=true`); they do not remove wall-clock time or client timeouts.

**Audio.** FFmpeg manual: `-an` skips audio. `-c copy` / `-c:a copy` stream-copies without decode. Copy fails when the output container cannot carry that audio codec. Dropping audio is the smaller first version. Copying AAC into MP4 is reasonable later. Re-encoding AAC uses FFmpeg’s native AAC encoder (docs: default AAC encoder, native). Via LA administers an AAC patent pool with per-unit fees.

**License.** FFmpeg is LGPL 2.1 or later. Optional GPL parts, and linking `libx264`/`libx265`, change the binary to GPL. FFmpeg legal checklist: do not use GPL libraries (notably `libx264`) if the LGPL checklist is the goal. Invoking a separate `ffmpeg` executable is not the same as linking `libavcodec` into the JVM; distributing that executable still requires complying with the license of **that build**. Patent mini-FAQ: FFmpeg developers are not lawyers; H.264 and MPEG-4 specs warn that patents may apply; commercial use can attract pool licensing.

H.264 patents: Via LA’s AVC page describes a portfolio license covering encoders and decoders in software, with unit fees after a 100,000-unit zero-fee band, plus separate streaming fees. OpenH264 FAQ: Cisco covers MPEG LA AVC royalties **only** for Cisco’s binary module, downloaded at install time, under stated conditions; building from OpenH264 source leaves patent fees with the distributor. x264 is GPL, with a separate commercial license from VideoLAN.

AAC patents: Via LA AAC page, joint license, per-unit fees starting at $0.98 in the first volume band on the fetched page.

**Operational cost.** Native binary per OS. FFmpeg.org ships source; Windows builds are third-party (gyan.dev, BtbN) linked from the download page. The service must find the binary, bound CPU/time, and kill the process on timeout. Disk: 100 MB input + PNG frames + output. PNG frames dominate; a 1080p PNG sequence is much larger than the compressed upload. Cap resolution and frame count.

**What this project would add.**

- Video endpoint or content-type branch; keep image `/api/convert` behavior.
- Global multipart 100 MB; image 50 MB check; swallow size; 413 messages for video vs image.
- Allow-list of containers/codecs after `ffprobe`.
- Temp workspace, frame extraction, per-frame ASCII, glyph raster (new; PNG export is otherwise later on the roadmap).
- Encode command, output download, ephemeral delete.
- Duration/frame/pixel caps, process timeout, concurrency limit.
- Frontend file picker, progress or at least a long wait, video download.
- Install notes for `ffmpeg`/`ffprobe` on Windows and Linux. `bootRun` binds `127.0.0.1`; local install is enough for stage 1.

### 2. JavaCV / ByteDeco bindings around FFmpeg

**Decode path.** JavaCV README: Java wrappers over JavaCPP Presets for FFmpeg (and OpenCV). Helper `FFmpegFrameGrabber` implements `FrameGrabber`. JavaCPP FFmpeg preset README shows the lower-level path: `avformat_open_input`, find video stream, `avcodec_find_decoder`, `avcodec_send_packet` / `avcodec_receive_frame`, `sws_scale` to RGB. Convert `Frame` to `BufferedImage` with `Java2DFrameConverter`, then run the existing ASCII pipeline.

**Encode path.** `FFmpegFrameRecorder` writes frames to a container. Same FFmpeg muxers and encoders as the native preset that was loaded.

**Input containers/codecs.** Same as the FFmpeg build inside the preset. JavaCV 1.5.14 (10 August 2026) upgraded to FFmpeg 8.1.2. The JavaCPP FFmpeg preset README on `master` currently names FFmpeg 9.0.2 and artifacts `ffmpeg-platform` vs `ffmpeg-platform-gpl`. Released FFmpeg on ffmpeg.org on this date: 9.1 (20 November 2026) and 9.0.3 (28 November 2026). The preset can lag the newest FFmpeg point release.

**Output.** Same ASCII-oriented choices as option 1, limited by whether the loaded preset is the LGPL build or the GPL build (`libx264` lives on the GPL side per FFmpeg LICENSE).

**100 MB in Spring.** Identical multipart rules.

**One HTTP request.** Same duration problem. In-process decode avoids per-frame process spawn, but ASCII conversion still dominates.

**Audio.** `FFmpegFrameGrabber` / `FFmpegFrameRecorder` expose audio streams. Copy vs drop is the same product choice; JavaCV 1.5.12 notes a fix for dropped frames with audio samples, so audio sync is a real recorder concern.

**License.** JavaCV `LICENSE.txt`: Apache License 2.0 **or** GPL v2+ with Classpath exception. That covers JavaCV itself. Bundled FFmpeg remains LGPL or GPL according to how the preset was built. Shipping `ffmpeg-platform-gpl` pulls GPL FFmpeg/x264 into the process. Patent notes for H.264/AAC/HEVC are unchanged.

**Operational cost.** No separate `ffmpeg` install; native libraries unpack from JARs per platform (`windows-x86_64`, `linux-x86_64`, …). README: 32-bit and 64-bit modules must not mix. Required software: Java SE 8 or newer, so Java 25 is inside the stated range. JavaCV 1.5.14 notes `parameters` and Java SE 8 minimum. This project did **not** run JavaCV on Java 25; compatibility is claimed by “Java SE 8 or newer,” not by a Java 25 CI log in the README.

JDK 25 `java` man page: native access is restricted; `--illegal-native-access=warn` is the default; a future release will deny by default. JavaCV loads JNI libraries, so `bootRun` and production start need `--enable-native-access=ALL-UNNAMED` (or module-path equivalent). A native crash in `libavcodec` can take down the Spring JVM. JEP 472 states that calling native code can crash the JVM.

**Maintenance.** GitHub releases: 1.5.14 on 10 August 2026, 1.5.13 on 22 February 2026. The project is active. README says API docs “currently lack”; samples are the practical guide.

**What this project would add.** Gradle dependencies (`javacv` + `ffmpeg` preset, platform classifier), native-access JVM flag, grabber/recorder lifecycle (`start`/`grab`/`record`/`stop`, `Frame.close()`), BGR/RGB conversion into the existing `BufferedImage` path, plus the same product work as option 1 (100 MB, raster, caps, download). Larger JARs than a CLI wrapper. Harder to sandbox untrusted video than a child process.

JavaCV is the right second choice if the deployment target cannot install FFmpeg, or if later work needs in-process filters. It is not the first choice while a CLI binary is acceptable.

### 3. JCodec (pure Java)

**Decode path.** README: `FrameGrab.createFrameGrab(...)`, `getNativeFrame()`, `AWTUtil.toBufferedImage` in `jcodec-javase`. Sample comments: “Getting a single frame from a movie (supports only AVC, H.264 in MP4, ISO BMF, Quicktime container)” and the same restriction for a sequence of frames.

**Encode path.** README: `AWTSequenceEncoder` / `SequenceEncoder.createWithFps` writes H.264 MP4 from `BufferedImage` or PNG files. That matches “ASCII raster frames → video” for MP4 only.

**Input containers/codecs (README, not assumed).**

Video codecs: H.264 Main decoder; H.264 Baseline encoder; VP8 decoder **I frames only**; VP8 encoder **I frames only**; MPEG-1/2 decoder; Apple ProRes; JPEG decoder; PNG decoder/encoder; DivX/Xvid.

Audio: SMPTE 302M decoder; AAC decoder (JAAD); RAW PCM. No AAC encoder (listed under future work).

Formats: MP4 (MOV) demuxer/muxer; MKV (Matroska) demuxer/muxer; MPEG PS/TS demuxer; WAV; MP3 demuxer; ADTS; DPX parser.

**WebM is not in the formats list.** VP8 support is I-frame only in the README, so a typical WebM clip is not a supported input. MOV is grouped with MP4. MKV demux/mux is listed, but the high-level `FrameGrab` samples only claim AVC in MP4/QuickTime. HEVC, VP9, and AV1 are absent. Phone MOV files that are HEVC would fail.

Git history after 0.2.5 includes 2021 commits for MKV frame grabs and partial VP8 interframes. Those commits are **not** what Maven Central publishes as 0.2.5. This report treats the README + Maven 0.2.5 as the supported surface unless the project vendors a later snapshot.

**Output.** H.264 Baseline MP4 from `SequenceEncoder`. README: encoded H.264 quality/bitrate “so much worse” than x264; encoder work is thin (CABAC and rate control still listed as future). ASCII glyphs would suffer more than with `libx264`. No documented VP9/WebM encoder. I-frame-only VP8 is a poor motion codec.

**100 MB in Spring.** Same multipart rules. Pure Java does not change the servlet ceiling.

**One HTTP request.** Worse than FFmpeg: README says pure-Java decode is typically an order of magnitude slower than native FFmpeg. A capped short clip might still finish; a long clip will not.

**Audio.** Can demux; AAC decode via JAAD; cannot encode AAC per README. Drop audio, or copy compressed AAC packets only if the project writes that mux path itself. Stream copy is not a documented high-level API in the README samples.

**License.** “Free software distributed under FreeBSD License.” No FFmpeg LGPL/GPL. H.264 decode/encode still sits under AVC patents; JCodec does not change Via LA’s pool.

**Operational cost.** Lowest ops: JAR only, no native binary, no JNI warnings. Highest product risk: format gaps, speed, encoder quality, stale Maven release.

**Maintenance.** Maven Central `org.jcodec:jcodec` `latestVersion` 0.2.5, timestamp 1560662990000 (2019-06-16 UTC). GitHub Releases page lists 0.2.3 and older, not 0.2.5. Default-branch commits continue sparsely; latest fetched commit date is 14 May 2025. README still documents 0.2.5 and says “There is virtually no documentation right now.”

**What this project would add.** Dependency, strict input allow-list (practically MP4/MOV with H.264), slower convert loop, Baseline encode, and a clear error for WebM/MKV/HEVC. That contradicts the roadmap’s candidate list unless the first video version deliberately accepts only MP4/H.264.

JCodec is the third real option because it can decode some MP4 and encode MP4 without native code. It is not a full answer for MP4/WebM/MOV/MKV.

## Why weaker options were dropped

### Browser: WebCodecs

W3C WebCodecs is a **Working Draft**, 19 November 2026 (`https://www.w3.org/TR/webcodecs/`). It is on the Recommendation track and is not a Recommendation. The spec gives `VideoDecoder` / `VideoEncoder` over `EncodedVideoChunk` / `VideoFrame`. It “does not specify or require any particular codec”; implementers may support any combination or none. The codec registry (Registry Draft, 24 September 2026) lists AV1, H.264, HEVC, VP8, VP9, and common audio codecs, and states it is non-normative and does not say whether a codec is patent-encumbered.

WebCodecs does not demux MP4/WebM/MOV/MKV. The spec notes that image decoders often demux, and that `VideoDecoder` is a different design. A browser pipeline would still need a separate demuxer/muxer, then either reimplement ASCII in JavaScript or upload every raw frame to the Java API. A 100 MB file plus decoded frames is a large memory load in the tab. Codec support varies by browser. This does not reuse the existing Java pipeline cleanly, and the spec is still a draft.

### Browser: ffmpeg.wasm

Official overview: WebAssembly port of FFmpeg, single-thread `@ffmpeg/core` and multi-thread `@ffmpeg/core-mt`. FAQ: encoding is several times slower than native FFmpeg; `@ffmpeg/core` is **GPL-2.0-or-later**; JS packages are MIT. README badge: stability **experimental**. FAQ: `writeFile()` inputs can exceed 2 GB if the browser allows; FFmpeg WASM heap can grow to 4 GB (32-bit WASM). 100 MB input is allowed by that FAQ, but decode + ASCII + encode of every frame in WASM is slower than native FFmpeg, and the existing converter is Java. Multi-thread cores need cross-origin isolation. Dropped as the main path; possible later as an optional client preview, not as the service implementation.

### JDK ImageIO / TwelveMonkeys as the video decoder

Verified: they read still images. They do not demux video.

### JavaFX Media

Playback of MP4 H.264/H.265 + AAC only. No WebM/MKV in the JavaFX 25 table. No documented frame-grab or encode API for this converter. JavaFX 25.0.3 release notes also record Ubuntu 26.04 playback breakage until libavcodec 62 support lands. Wrong tool.

### OpenCV `VideoCapture` / JavaCV OpenCV grabber

OpenCV docs: `VideoCapture` opens a file through a backend such as `CAP_FFMPEG` or GStreamer. That is another native FFmpeg/GStreamer dependency, not a separate codec stack. JavaCV already exposes `OpenCVFrameGrabber` and `FFmpegFrameGrabber`. Using OpenCV only to decode frames adds a second native library without improving encode.

### GStreamer CLI or plugins

GStreamer FAQ: LGPL 2.1 framework; some plugins use GPL libraries; plugin-based demux/decode; `gst-launch-1.0` exists. It can extract and encode frames, but this Java service would still shell out or use JNI, and Windows deployment is a second native stack beside the simpler FFmpeg CLI. Dropped as a duplicate of option 1 with a less common Windows story. Individual GStreamer plugin codec coverage was not exhaustively listed.

### Other Java wrappers (JAVE, Xuggler, Hummingbird)

Not selected. Primary maintenance and Java 25 status were not fully verified on owner pages during this pass. JavaCV is the maintained ByteDeco binding that primary READMEs document. A thin `ProcessBuilder` around FFmpeg CLI needs no extra wrapper library. JDK 25 `ProcessBuilder` is the standard process API.

### HEVC / AV1 as first output

AV1 has an Alliance for Open Media no-charge patent license for implementations, but encode is slower and browser support was not measured here. HEVC encode pulls `libx265` (GPL) and Access Advance. First output should stay H.264 or VP9.

## Open product decisions this report does not close

- Exact input allow-list. Evidence supports starting with **MP4 and MOV (H.264)** and adding **WebM (VP8/VP9)** and **MKV** once `ffprobe` allow-lists exist. JCodec cannot honestly promise that set.
- Output container. Evidence supports **MP4** for playback, with VP9/WebM as the patent-friendlier alternative.
- Audio: drop vs copy.
- Duration / frame / resolution caps for the synchronous window before item 3.
- Whether ASCII video frames are drawn with the same IBM Plex Mono raster as a future PNG export.
- Which FFmpeg build (LGPL vs GPL/`libx264`) the project is willing to distribute.

## Sources

Checked 22 December 2026.

### FFmpeg

- License and legal considerations: https://ffmpeg.org/legal.html
- LICENSE (LGPL 2.1+, GPL parts, libx264/libx265): https://ffmpeg.org/doxygen/trunk/md_LICENSE.html
- `ffmpeg` manual (stream copy, `-an`, extract frames, image sequence to video, `-t`): https://ffmpeg.org/ffmpeg.html
- Formats (`image2`, `matroska`/WebM, `mov/mp4/3gp`): https://ffmpeg.org/ffmpeg-formats.html
- Codecs (`libx264`, `libvpx`, `ffv1`, `png`, `libopenh264`): https://ffmpeg.org/ffmpeg-codecs.html
- FAQ 3.2 encode pictures into movies: https://ffmpeg.org/faq.html
- `ffprobe`: https://ffmpeg.org/ffprobe.html
- Download / current releases 9.1 and 9.0.3: https://ffmpeg.org/download.html
- `allcodecs.c` H.264 decoder/encoder symbols: https://www.ffmpeg.org/doxygen/trunk/allcodecs_8c.html
- Native H.264 decoder source: https://svn.ffmpeg.org/doxygen/7.0/libavcodec_2h264dec_8c_source.html

### Java / ImageIO / JavaFX / JNI

- JDK 25 `javax.imageio` standard plugins: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/package-summary.html
- JDK 25 `ImageIO`: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageIO.html
- JDK 25 `ProcessBuilder`: https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/ProcessBuilder.html
- JDK 25 `java` native access: https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html
- JDK 25 restricted methods: https://docs.oracle.com/en/java/javase/25/core/restricted-methods.html
- JEP 472: https://openjdk.org/jeps/472
- JavaFX 25 media types: https://docs.oracle.com/en/java/java-components/javafx/25/docs/javafx.media/javafx/scene/media/package-summary.html
- JavaFX 25 release notes: https://docs.oracle.com/en/java/java-components/javafx/25/release-notes/
- TwelveMonkeys formats: https://haraldk.github.io/TwelveMonkeys/

### Spring / Tomcat

- Spring Boot 4.2.1 MVC how-to, multipart: https://docs.spring.io/spring-boot/4.2.1/how-to/spring-mvc.html
- Spring Boot multipart how-to (current): https://docs.spring.io/spring-boot/how-to/spring-mvc.html
- Common application properties: https://docs.spring.io/spring-boot/appendix/application-properties/index.html
- `MultipartProperties` 4.2.0: https://docs.spring.io/spring-boot/api/java/org/springframework/boot/servlet/autoconfigure/MultipartProperties.html
- Spring `DataSize`: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/util/unit/DataSize.html
- Spring MVC async requests: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html
- Tomcat 11 HTTP connector (`maxSwallowSize`, timeouts): https://tomcat.apache.org/tomcat-11.0-doc/config/http.html

### JavaCV / JCodec

- JavaCV README: https://raw.githubusercontent.com/bytedeco/javacv/master/README.md
- JavaCV LICENSE: https://raw.githubusercontent.com/bytedeco/javacv/master/LICENSE.txt
- JavaCV releases (1.5.14, 10 August 2026): https://github.com/bytedeco/javacv/releases
- JavaCPP Presets README: https://raw.githubusercontent.com/bytedeco/javacpp-presets/master/README.md
- JavaCPP FFmpeg preset README (`ffmpeg-platform` vs `ffmpeg-platform-gpl`): https://raw.githubusercontent.com/bytedeco/javacpp-presets/master/ffmpeg/README.md
- JCodec README: https://raw.githubusercontent.com/jcodec/jcodec/master/README.md
- JCodec GitHub releases: https://github.com/jcodec/jcodec/releases
- JCodec commits: https://github.com/jcodec/jcodec/commits/master
- Maven Central `org.jcodec:jcodec` 0.2.5: https://search.maven.org/solrsearch/select?q=g:org.jcodec+AND+a:jcodec&rows=5&wt=json

### Browser

- WebCodecs WD 19 November 2026: https://www.w3.org/TR/webcodecs/
- WebCodecs codec registry, 24 September 2026: https://www.w3.org/TR/webcodecs-codec-registry/
- ffmpeg.wasm overview: https://ffmpegwasm.netlify.app/docs/overview
- ffmpeg.wasm FAQ (license, speed, max input size): https://ffmpegwasm.netlify.app/docs/faq
- ffmpeg.wasm README: https://raw.githubusercontent.com/ffmpegwasm/ffmpeg.wasm/main/README.md

### Containers, codecs, patents

- ISO/IEC 14496-12:2026 catalog (edition 8, published 2026-04-22): https://www.iso.org/standard/85596.html
- Matroska basics: https://www.matroska.org/technical/basics.html
- WebM FAQ (codecs, royalty-free statement, Sisvel): https://www.webmproject.org/about/faq/
- WebM license index: https://www.webmproject.org/license/
- AOMedia Patent License 1.0: https://aomedia.org/license/patent-license/
- Via LA AVC/H.264: https://www.via-la.com/licensing-2/avc-h-264/
- Via LA AAC: https://www.via-la.com/licensing-2/aac/
- x264 GPL: https://www.videolan.org/developers/x264.html
- OpenH264 FAQ (BSD source; Cisco binary patent grant conditions): https://www.openh264.org/faq.html
- Access Advance HEVC pool page: https://accessadvance.com/hevc-advance-patent-pool/
- OpenCV `VideoCapture` backends: https://docs.opencv.org/4.x/d8/dfe/classcv_1_1VideoCapture.html
- GStreamer docs: https://gstreamer.freedesktop.org/documentation/
- GStreamer license FAQ: https://gstreamer.freedesktop.org/documentation/frequently-asked-questions/general.html

### Project files

- `docs/roadmap.md`, `src/main/resources/application.properties`, `docs/reports/upload-file-size-limit.md`

## Sources that could not be fully verified

- GitHub HTML for `https://github.com/bytedeco/javacv` and `https://github.com/jcodec/jcodec` returned almost empty repository shells. Raw README, LICENSE, releases, and commits URLs were used instead.
- `https://github.com/ffmpegwasm/ffmpeg.wasm` HTML was similarly thin; raw README and official docs were used.
- ISO/IEC 14496-12 full standard text is paywalled. Only the ISO catalog abstract and FFmpeg’s ISOBMFF demuxer notes were read.
- `https://www.iso.org/standard/88737.html` returned 404. The current edition page is `https://www.iso.org/standard/85596.html`.
- Access Advance HEVC page fetched, but the useful content was a rate graphic; HEVC fee details are unverified.
- WebM license index page is a short hub; patent/royalty statements were taken from the WebM FAQ.
- GStreamer license URL `.../application-development/introduction/license.html` returned 404; the general FAQ license section was used.
- JavaCV on Java 25 was not executed in this research. README requires Java SE 8 or newer.
- JCodec 0.2.5 on Java 25 was not executed.
- Browser `<video>` support matrices for FFV1/MKV and VP9/WebM were not taken from a single primary browser vendor table.
- Reverse-proxy and browser idle timeouts for a multi-minute synchronous convert were not verified.
- Whether a given third-party Windows FFmpeg build enables `libx264`, `libvpx`, and native HEVC decode must be checked on the binary the project actually installs (`ffmpeg -encoders` / `-decoders`).
- Via LA and Access Advance pages are owner statements about patent pools, not a legal opinion for this repository.
