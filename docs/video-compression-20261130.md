# Video compression beta candidate (2026-11-30)

Scope: optional default-on Morphe patch for futatter 3.1.1 ARM64. The original 3,000,000-byte Dart check remains intact. The conservative target is 2,850,000 bytes; final acceptance requires the actual output to fit both the stock limit and any known board limit. The current picker integration uses the stock limit for all boards. No board-specific limit increase, image compression, external service or automatic submission is introduced.

The engine uses Android MediaExtractor, MediaCodec, MediaMuxer and EGL/GLES APIs, with no additional third-party binary or library. It downsizes without upscaling, preserves supported AAC audio, rejects unsupported tracks/HDR, bounds retries and duration, and writes a separate app-cache MP4. The picker hook only handles a single oversized MP4/WebM in a recognized attachment picker; generic import and image-only paths are left alone. A failure returns an explicit picker error rather than claiming success. Codec support varies by device; WebM with unsupported audio is not supported by this candidate.

## Verified gates

- Host VideoBudgetContractTest: 22 assertions passed.
- Android javac and D8 compilation passed.
- Physical ARM64 device: native engine compressed a roughly 11-second 4K AVC/AAC sample to 2,945,349 bytes, 1280x720 AVC with AAC preserved. Both the stock and img limits passed. The soft target was exceeded but the hard limit passed. The source was not modified and no file was uploaded.
- Gradle offline build with `-Pversion=0.4.5-beta.1` succeeded.
- The generated MPP applied all nine public patch definitions to the stock APK; the old eight and the new video patch each passed application. The advertising patch is absent. This is application verification, not a runtime regression test of all features.
- An isolated clone installed and launched on a physical device, opened img, opened the new-thread composer and reached the attachment picker. Selection, execution of the injected result hook in that flow, and delivery of the compressed attachment to Dart are not verified. The test clone was removed without submitting a post.

## Release boundary

This is a video-only candidate; image NG remains at the previously documented host-proof boundary. No full in-app attachment or post success is claimed. Stable release metadata is unchanged. Rebuild with the explicit beta version above. Real posting is reserved for the owner. The remaining gate is selection of the intended video through the stock attachment UI and verification of the compressed result returned to the composer, without submission. A generic picker invocation that does not match the guarded MIME filters remains a possible integration gap.
