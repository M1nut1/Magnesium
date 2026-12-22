#!/bin/bash
# Compila la libreria nativa per tutti i sistemi. Serve: rustc, ziglang (pip) e i sorgenti di Rust
# (https://github.com/rust-lang/rust, cartella library) oppure i componenti rust-std dei vari target.
# Uso: CORE=/cartella/con/libcore/per/target ./build.sh cartella_di_uscita
set -e
cd "$(dirname "$0")"; OUT=$(realpath -m "$1"); export RUSTC_BOOTSTRAP=1; T=$(mktemp -d)
one() { # target rust, target zig, file
  mkdir -p "$OUT/$(dirname "$3")"
  rustc --edition 2021 --crate-name magnesium --crate-type lib --emit=obj -C opt-level=3 -C panic=abort -C codegen-units=1 -C overflow-checks=off \
    --cap-lints allow --target $1 -L ${CORE:-/nonexistent}/$1 -o $T/m.o src/lib.rs
  python3 -m ziglang cc -target $2 -shared -nostdlib -s -o $T/lib $T/m.o $4
  cp $T/lib "$OUT/$3"; rm -f $T/*
}
one x86_64-pc-windows-msvc x86_64-windows-gnu windows-x64/magnesium.dll "-Wl,--no-entry"
one aarch64-pc-windows-msvc aarch64-windows-gnu windows-arm64/magnesium.dll "-Wl,--no-entry"
one x86_64-apple-darwin x86_64-macos macos-x64/libmagnesium.dylib
one aarch64-apple-darwin aarch64-macos macos-arm64/libmagnesium.dylib
one x86_64-unknown-linux-gnu x86_64-linux-gnu linux-x64/libmagnesium.so
one aarch64-unknown-linux-gnu aarch64-linux-gnu linux-arm64/libmagnesium.so
