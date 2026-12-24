#!/usr/bin/env bash
# Ses motorunu ve küçük tanıma modelini indirir, sha256 ile doğrular.
set -euo pipefail
cd "$(dirname "$0")"
B=https://github.com/k2-fsa/sherpa-onnx/releases/download
M=sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01
T=$(mktemp -d)
curl -fsSL --retry 3 -o "$T/a.aar" "$B/v1.13.8/sherpa-onnx-static-link-onnxruntime-1.13.8.aar"
curl -fsSL --retry 3 -o "$T/m.tar.bz2" "$B/kws-models/$M.tar.bz2"
sha256sum -c - <<S
b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471  $T/a.aar
f170013b4716e41b62b9bfd809687c207cef798ef9bc6534d524e17af9b6561a  $T/m.tar.bz2
S
mkdir -p app/libs app/src/main/assets/kws
cp "$T/a.aar" app/libs/sherpa-onnx.aar
tar xjf "$T/m.tar.bz2" -C "$T"
for p in encoder decoder joiner; do cp "$T/$M/$p-epoch-12-avg-2-chunk-16-left-64.int8.onnx" "app/src/main/assets/kws/$p.onnx"; done
cp "$T/$M/tokens.txt" app/src/main/assets/kws/tokens.txt
