# アプリアイコンの制作元

`AppIcon-original.png` は iOS リポジトリのコミット `8f7b4cd` にある
`design/AppIcon-original.png` をそのまま複製した、1254×1254 px の RGB 原画です。

## 書き出し

Python 3 と WebP・LittleCMS 対応の Pillow が必要です。制作時に Pillow 11.3.0 を使用しました。
リポジトリのルートから次のコマンドを実行すると、ランチャーリソースを更新します。掲載用画像を再生成するときだけ `--write-play-icon` を指定します。
Android のビルド時にはこのスクリプトを実行しません。

```sh
python3 design/generate-icons.py
```

比較画像を確認する場合は `--preview-dir` に一時ディレクトリを指定します。
92・90・88・86・84 dp を円形と角丸四角形で、192 px と 48 px の両方に書き出します。
`--ios-reference` に現行 iOS カタログ用 PNG を指定すると、比較画像に追加できます。

- カラーのアダプティブアイコンは 108×108 dp の背景に合成済み原画を中央 88×88 dp で配置します。
  4 倍解像度の 432×432 px で書き出し、原画の周囲 10 dp は端の画素を延長します。
  主図柄は幅約 60 dp です。比較用マスクの表示領域は中央 72 dp です。
  円弧のフェード・陰影を保つため、前景は透明で、図柄と背景に相対移動はありません。
- 専用のモノクロ版は最低 RGB チャンネルを基に原画の白い部分をアルファへ変換します。
  時計と矢印の輪郭を維持しながら、淡い陰影を除きます。背景は透過です。
- 通常用・円形用は `mipmap-anydpi` のアダプティブ定義から同じレイヤーを参照します。
  最低対応の API 26 でアダプティブアイコンを使用できるため、旧 OS 向けの密度別ランチャー画像は生成しません。
- `google-play-icon.png` は原画から直接縮小した 512×512 px の sRGB RGBA PNG です。
  全画素のアルファは不透明で、外周のマスクや影は加えていません。
  この画像と原画はアプリのリソースフォルダ外にあります。

## Google Play フィーチャーグラフィック

`google-play-feature-graphic.png` は Google Play のメインストア掲載情報用です。
出力は 1024×500 px の sRGB、アルファなし 24 ビット RGB PNG です。

- `AppIcon-original.png` と `google-play-icon.png` を参照し、原画から採った青緑・青を、
  白い文字が読みやすい明度に調整して横長のグラデーションに使用しています。
- 左の時計は原画の針、円弧、矢印、右端のフェードをベクターパスで再構成しています。
  右には「最後にいつやった？」と「前回の実施日をひと目で。」を白系で配置しています。
  主要な要素は縦横とも中央寄りに配置しています。
- 書体は Noto Sans CJK JP の Bold と Regular（Sans 2.004、SIL Open Font License 1.1）です。
  商用の画像制作に利用でき、フォントファイルは同梱していません。
  [配布元](https://github.com/notofonts/noto-cjk/tree/Sans2.004/Sans/OTF/Japanese)・
  [ライセンス](https://github.com/notofonts/noto-cjk/blob/Sans2.004/Sans/LICENSE)

macOS、Swift（Xcode または Command Line Tools）、上記配布元の OTF 2点を使用します。
リポジトリのルートで次を実行します。フォントのパスは手元の配置に合わせます。

```sh
swift design/generate-feature-graphic.swift \
  /path/to/NotoSansCJKjp-Regular.otf /path/to/NotoSansCJKjp-Bold.otf \
  design/google-play-feature-graphic.png
```

第4引数に既存の確認用ディレクトリを指定すると、512×250 px・256×125 px の縮小版と
掲載用アイコンとの比較画像を書き出します。確認用画像は `build/` 等に保存します。
制作スクリプトは Android のビルドから独立しています。

[Google Play のプレビュー素材仕様](https://support.google.com/googleplay/android-developer/answer/9866151)
（2026-11-29 確認）。
