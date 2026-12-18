# MediaPipe AAR for Klipp Lab's CI

`mediapipe-tasks-klipp.aar`: Klipp's own MediaPipe build (Face Landmarker and Object Detector, Apache-2.0), made by
`tools/mediapipe/build.sh` on the xiaomi-17u branch (from MediaPipe's public tag v1.2.3 with Klipp's patches - the
build, its inputs and its source are described in `tools/mediapipe/README.md` there). Built on Klipp Lab's
self-hosted runner; `built-from.txt` is the hash of the `tools/mediapipe` files it was built from. The workflow on
GitHub's runners takes it from here only when that hash matches, and builds MediaPipe itself otherwise.
