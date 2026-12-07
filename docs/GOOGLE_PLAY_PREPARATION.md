# 最後にいつやった？ — Google Play公開準備

STEP 12-7D完了。2026-12-07（JST）にユーザーが正式公開を確認した。初回開発・公開工程は完了。

## 確定済みの基本情報

| 項目 | 設定値 |
|---|---|
| 掲載名／端末表示名 | 最後にいつやった？／いつやった？ |
| applicationId | `org.refirio.lastdone` |
| versionName／versionCode | `1.0`／`1` |
| minSdk／targetSdk／compileSdk | `26`／`36`／`37.1` |
| アプリの種類／カテゴリ | アプリ／仕事効率化 |
| 既定の言語／初回配信地域 | 日本語／日本のみ |
| 価格／アプリ内広告／アプリ内課金 | 無料／なし／なし |
| アカウント登録 | 不要 |
| サポートメール | refirio@gmail.com |
| サポートサイト | [お問い合わせ](https://refirio.org/contact/) |
| プライバシーポリシー | [公開ページ](https://refirio.org/page/privacypolicy) |

初回公開で選択したタグは「仕事効率化」と「ライフスタイル」。タグは任意で最大5件。作業記録・家事管理に関連する候補を、Play Consoleに表示される一覧から確認する。[カテゴリとタグ](https://support.google.com/googleplay/android-developer/answer/9859673)

## 承認済みの掲載文言

### アプリ名

```text
最後にいつやった？
```

### 短い説明

```text
フィルター掃除やシーツ交換など、日々の作業を記録し、最終実施日と経過日数を一覧で確認できます。
```

### 詳しい説明

```text
「最後にいつやったっけ？」

フィルター掃除、シーツ交換、歯ブラシの交換、エアコンの掃除など、日々の作業や定期的なメンテナンスの実施日を記録するアプリです。

ホーム画面では、項目ごとの最終実施日と経過日数を一覧で確認できます。

【主な機能】

■ 簡単に実施日を記録
作業が終わったら、項目を開いて「今日やった！」をタップ。過去の日付を指定して記録することもできます。

■ 実施履歴の管理
過去の実施履歴を確認できます。記録した日付の変更や、不要な履歴の削除も可能です。

■ 項目を使いやすく整理
項目にアイコンやメモを設定できます。項目を長押しして、使いやすい順に並び替えることもできます。

■ 削除した項目の復元
削除した項目は、削除から168時間が経過する前なら「最近削除した項目」から復元できます。

■ ライトモード・ダークモード対応
端末の設定に合わせて、アプリの表示が切り替わります。

記録は端末内に保存されます。端末の設定によっては、Android標準のバックアップや端末間転送の対象となります。

アカウント登録は不要です。無料で利用でき、広告やアプリ内課金もありません。
```

文字数はアプリ名 **9／30**、短い説明 **47／80**、詳しい説明 **501／4,000**。末尾改行を除き、本文内の改行・空行を含むUnicodeコードポイントで計数した。詳しい説明は改行を除くと476文字。

記録、経過日数、履歴編集、長押し並び替え、復元、テーマ切り替えはAndroidの実装と一致する。「168時間が経過する前」は期限到達時に復元不可となる挙動を表す。履歴の削除と復元対象となる項目の削除は別の機能として説明している。端末内保存に続けてOS標準バックアップ・端末間転送の可能性を明記している。iOS版の公開説明とは主要機能の説明が整合し、操作・復元期限・バックアップの記載はAndroid版の仕様に対応する。順位、認定、値引き、未実装機能などを示す表現は確認されず、承認済み文言を維持する。初回審査の結果はSTEP 12-7の記録を参照する。[掲載項目と文字数制限](https://support.google.com/googleplay/android-developer/answer/9859152) · [メタデータポリシー](https://support.google.com/googleplay/android-developer/answer/9898842) · [iOS版の公開掲載](https://apps.apple.com/jp/app/id6834817065) · [アプリ仕様](SPEC.md) · [Android設計](ANDROID_DESIGN.md)

## 掲載素材と入力欄

全14枚をユーザー確認済み。次のパスはリポジトリルートからの相対パス。各スクリーンショット枠は番号順で登録する。PNGの寸法、色形式、容量を現物から確認済み。

| メインのストア掲載情報の入力欄 | 順 | ファイル | 寸法（px） | 容量（B） |
|---|---:|---|---:|---:|
| アプリアイコン | — | `design/google-play-icon.png` | 512×512 | 236,407 |
| フィーチャーグラフィック | — | `design/google-play-feature-graphic.png` | 1024×500 | 378,760 |
| スマートフォン | 1 | `release/screenshots/phone/01-home.png` | 1080×1920 | 160,170 |
| スマートフォン | 2 | `release/screenshots/phone/02-detail.png` | 1080×1920 | 164,342 |
| スマートフォン | 3 | `release/screenshots/phone/03-date-entry.png` | 1080×1920 | 129,915 |
| スマートフォン | 4 | `release/screenshots/phone/04-edit.png` | 1080×1920 | 133,082 |
| 7インチタブレット | 1 | `release/screenshots/tablet-7inch/01-home.png` | 1200×1920 | 133,241 |
| 7インチタブレット | 2 | `release/screenshots/tablet-7inch/02-detail.png` | 1200×1920 | 136,578 |
| 7インチタブレット | 3 | `release/screenshots/tablet-7inch/03-date-entry.png` | 1200×1920 | 164,539 |
| 7インチタブレット | 4 | `release/screenshots/tablet-7inch/04-edit.png` | 1200×1920 | 110,950 |
| 10インチタブレット | 1 | `release/screenshots/tablet-10inch/01-home.png` | 1600×2560 | 153,154 |
| 10インチタブレット | 2 | `release/screenshots/tablet-10inch/02-detail.png` | 1600×2560 | 155,618 |
| 10インチタブレット | 3 | `release/screenshots/tablet-10inch/03-date-entry.png` | 1600×2560 | 199,797 |
| 10インチタブレット | 4 | `release/screenshots/tablet-10inch/04-edit.png` | 1600×2560 | 139,561 |

アイコンは32ビットRGBA PNG、sRGB。フィーチャーグラフィックは24ビットRGB PNG、アルファなし、sRGBで「最後にいつやった？」「前回の実施日をひと目で。」を表示する。スクリーンショットはすべてアルファなし24ビットRGB PNGで、実画面を撮影したもの。容量、寸法、縦横比は公開向けの一般条件と公式撮影ガイドの範囲内。スマートフォン4枚は9:16かつ1080×1920で、スクリーンショットを使う一部のおすすめ掲載面向けの推奨を満たす。

**タブレットの受け付けはSTEP 12-6で確認する。** 公式撮影ガイドは7インチ・10インチ枠に縦10:16を挙げている。Play Consoleヘルプの大画面向け案内は縦9:16を案内している。一般公開の要件と大画面・おすすめ掲載向けの案内を分け、両方の枠で登録・プレビューを確認する。[Google Playの画像要件](https://support.google.com/googleplay/android-developer/answer/9866151) · [Android公式撮影ガイド](https://developer.android.com/google/play/requirements/screenshots-android-cli)

### 素材を更新する場合

- 撮影専用AVD `LastDoneShots`、API 37、arm64、16 KBページ環境。スマートフォンは1080×1920・420 dpi（幅約411 dp）、7インチ相当は1200×1920・320 dpi（600 dp）、10インチ相当は1600×2560・320 dpi（800 dp）。
- 日本語、日本時間、縦向き、ライトモード、フォント倍率1.0、同一壁紙・ダイナミックカラーで統一。SystemUIのデモモードで9:41と充電残量100%を表示し、ネットワークアイコンと通知を非表示にした。
- 架空データの撮影基準日は2026-11-29。ホームの順は 🧹フィルター掃除（当日）、🛏️シーツ交換（前日）、🪥歯ブラシ交換（5日前）、🧽エアコン掃除（9日前）。
- 01はホーム一覧。02はフィルター掃除の詳細、履歴は11/29・11/25・11/21、メモは「空気清浄機のフィルターのほこりを取る。」。03は未登録の11/27を選択した日付ダイアログを保存前に撮影し、その後キャンセル。04は同じ項目の編集画面で、メモと最近使ったアイコン4点を表示。
- 撮影には基準コミット `106a1ef16d5f5b8c351cfd73a24f167e6e58b241` 相当のSTEP 11-6D最適化済み検証用Release APK `release-test-37.apk` を使用した。SHA-256は `1f1dd239d91d2d7d389a3cbc62debb0e986ee06f19179cba69f6551339e787ff`。撮影専用環境で架空データをUIから投入し、ADBの画面キャプチャを原寸のままRGB PNGに変換した。iOS版とは撮影順と題材を揃えた。
- 素材制作の詳細と必要なツールは[制作README](../design/README.md)を参照。再生成には[アイコン用スクリプト](../design/generate-icons.py)と[フィーチャーグラフィック用スクリプト](../design/generate-feature-graphic.swift)を使用する。

## 初回公開用の署名済みAAB

| 項目 | 内容 |
|---|---|
| 基準 | `main`／`106a1ef16d5f5b8c351cfd73a24f167e6e58b241` |
| 掲載素材確認時のHEAD | `main`／`1ea3a5a3cc4099c923a4f0d9ee7d79ecab2e95ad` |
| バリアントとバージョン | Release、1.0（versionCode 1） |
| AAB | `/Users/refirio/Documents/AndroidReleases/LastDone/1.0-build1/release/app-release.aab` |
| AAB容量・SHA-256 | 16,957,032バイト／`642e5dfcea88db25fe044260a1d5121f8db8ade283d8bdc2712a263c3b3b722c` |
| mapping.txt SHA-256 | `4287a3b7156de149775639571d2897a82492828beb0bcf2a3b87a5098c4a2a5f` |
| 検証済み | STEP 12-3Cで全4,259エントリの署名、R8・リソース縮小、bundletool 1.18.3の `validate` を確認 |
| 16 KB | `PAGE_ALIGNMENT_16K`、4 ABI・8本のネイティブライブラリの全 `PT_LOAD` が16 KBアラインメント |
| マッピング | 保管済みの `mapping.txt` とAAB内の `proguard.map` がバイト単位で一致 |
| 署名・配布 | Google Play App Signingを使用。正式AABはアップロード・内部テスト配信済み |

```text
1.0-build1/
  release/
    app-release.aab
    mapping.txt
  release-info.txt
  SHA256SUMS.txt
```

保管フォルダをカレントディレクトリにして `shasum -a 256 -c SHA256SUMS.txt` を実行する。STEP 12-4Eの開始・終了時に両ファイルを照合。基準コミットから素材確認時のHEADまでの差分は、掲載素材と制作関連ファイルに限定される。掲載素材や本資料の追加だけでAABを再生成する必要はない。

## プライバシーポリシー

2026-11-29に公開URLへHTTPSでアクセスし、HTTP 200とアプリ内リンク先の一致を確認した。iOS版・Android版の両方への適用、端末内保存、OS標準バックアップと端末間転送、削除と168時間の復元期限、アプリ本体とWebサイト側の広告・アクセス解析の区別、問い合わせ導線を確認した。現行の公開ページを使用する。[公開プライバシーポリシー](https://refirio.org/page/privacypolicy)

STEP 12-6G-5ではCodexの環境から公開ページを取得できなかった。審査提出前にユーザーがブラウザーで正常表示を確認した。

## 内部テストと公開前の技術確認

2026-12-06に1.0（versionCode 1）を内部テストで配信。Ainmel KB1004S、Android 16（API 36）にGoogle Play経由でインストールした。初回起動は5/5項目、主要機能は14/14項目OK。インストール元・開始元ともに `com.android.vending`。base、arm64-v8a split、日本語splitの計3本で署名検証成功。debuggable・testOnlyは無効。アプリ本体の修正を必要とする問題は確認されていない。

### 署名鍵とデベロッパー確認

| 証明書 | SHA-256 | 照合結果 |
|---|---|---|
| アップロード鍵 | `35:03:B9:DF:7C:EE:A5:AB:2E:3C:A5:31:B8:FC:56:D6:0E:1A:5B:08:BF:AA:DC:2C:6D:12:60:E5:58:AF:9F:F9` | 正式Release AABと一致 |
| 以前のアプリ署名鍵 | `1F:0E:AA:03:E8:0A:3C:4C:FC:6E:9F:30:61:A7:55:CD:04:6E:46:4B:9C:62:44:4E:1E:AE:98:42:74:FD:00:EA` | Android 16配信APKのv3署名と一致 |
| 従来方式 | `20:C2:A2:05:0F:60:C4:A5:C8:FA:B3:3F:C7:F8:54:B2:6E:4A:1E:E0:4C:D8:F6:05:F9:49:F7:96:93:BE:F4:78` | v3.2内の証明書と一致 |
| ポスト量子暗号方式 | `13:A6:9B:86:43:36:79:94:CF:E1:8B:B6:0F:57:1E:0B:40:33:CF:F8:16:2E:08:EC:24:DB:A3:66:80:7D:61:83` | v3.2内の証明書と一致 |

Android 17向けv3.2署名の暗号学的検証は未実施。Androidデベロッパー確認画面で `org.refirio.lastdone` の登録と、アプリ署名鍵3個のフィンガープリントの一致を確認済み。アカウントのIDページに追加手続きの要求や警告は見当たらず、現時点で追加の鍵登録・認証は不要と判断した。[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756)

### 最低対応OS

正式AABはminSdk 26、Android 16実機向け配信APKはminSdk 32。Play Consoleのデバイスカタログは全18,445モデル対応。

| API | 対応モデル数 |
|---|---:|
| 25 | 0 |
| 26 | 258 |
| 27 | 1869 |
| 28 | 1546 |
| 29 | 2205 |
| 30 | 2577 |
| 31 | 1397 |
| 32 | 82 |

カタログはAPI 26からの対応と整合する。配信APKのminSdkが変更される正確な条件と、API 26〜31でのPlay経由のインストールは未検証。開発段階でAPI 26の動作確認済みのため、旧OSへの追加配信テストは今回の提出条件にしない。

### ネイティブデバッグシンボル

STEP 12-6G-2の方針Bを採用し、警告を残して公開する。正式AABの4 ABI・8本は配布元AARの時点でstrip済みで、動的シンボルのみ保持する。有効な追加シンボルの提供は確認できなかった。Gradle設定・依存関係の変更やAABの再作成は行わない。Android Vitalsでネイティブ障害を解析するとき、関数名やソース位置を解決できない場合がある。[ネイティブシンボルの公式ガイド](https://developer.android.com/build/include-native-symbols)

| ABI | `libandroidx.graphics.path.so`（`androidx.graphics:graphics-path:1.0.1`）のBuild ID | `libdatastore_shared_counter.so`（`androidx.datastore:datastore-core-android:1.3.0`）のBuild ID |
|---|---|---|
| arm64-v8a | `a7846ae06d6bf6cf63fa7c5e056b5de493c71567` | `b067bf819bd1e0bc222b6635bd1e0f13a3496ce8` |
| armeabi-v7a | `fa98a997cdd9b43f190a4bd20f3dad441b4062f0` | `43a0dd650e1c60634d0dc86aee550726f01b6717` |
| x86 | `56b3f97a7efb05fc89674cf68f6c27847a93860b` | `5419e46fdfcd7a2219f40ebcb66b963e21a540ce` |
| x86_64 | `f3e82b0a78f4c567cca77fe6c132199d806987d1` | `390027ec884085a508e1b00307193b74052ff64b` |

## STEP 12-7 — 製品版の審査・公開

### 正式公開結果（STEP 12-7D）

| 項目 | ユーザー確認結果 |
|---|---|
| アプリ | 最後にいつやった？（`org.refirio.lastdone`） |
| リリース | 1.0（versionCode 1）。内部テスト済みの正式Release AABを再利用 |
| 提出 | 2026-12-06 18:15頃（JST）。管理対象の公開はオフ |
| 審査 | 承認。指摘・修正要求なし。正確な承認時刻は未確認 |
| 正式公開 | 2026-12-07（JST）に公開を確認。正確な公開反映時刻は未確認 |
| 配信・価格 | 日本、無料 |
| 掲載ページ | [Google Playの正式掲載ページ](https://play.google.com/store/apps/details?id=org.refirio.lastdone) |
| 公開後 | 正式掲載ページの表示と一般ユーザーとしてのインストールはともにOK |

### 公開工程チェックリスト

- [x] 正式Release AABを内部テストで実機確認し、同じ1.0（versionCode 1）を製品版で再利用した。
- [x] 日本向け・無料で製品版を審査に提出した。提出前にユーザーがプライバシーポリシーの正常表示を確認した。
- [x] 審査承認、正式なストア掲載ページの表示、一般ユーザーとしてのインストールをユーザーが確認した。

STEP 12-7Dの記録更新をもって初回開発・公開工程は完了。公開後の確認範囲は上表に記載した項目。ネイティブシンボルの制約、Android 17向けv3.2の暗号学的検証、API 26〜31へのPlay実配信、配信APKのminSdk変更条件、標準バックアップの申告解釈は従来の留意事項として残る。[申告資料](GOOGLE_PLAY_DECLARATIONS.md)

[リリースの準備と公開](https://support.google.com/googleplay/android-developer/answer/9859348)

## 将来のアップデートと適応品質

2026-11-29時点で折りたたみ端末用の掲載画像は先行登録可能。Googleは2027年4月から、新規公開・掲載情報更新時にスマートフォン標準2枚に加え折りたたみ端末用3枚を求め、折りたたみ端末のTier 3適応品質を公開・更新の基準にすると案内している。この追加要件は現時点の初回掲載要件と時期が異なる。適用後に提出する場合は最新資料で対象範囲を再確認し、閉じた状態と展開状態の撮影、回転・折りたたみ・ウィンドウ変更時の状態保持を実機またはエミュレーターで検証する。[Googleの要件変更告知](https://developer.android.com/blog/posts/google-play-adaptive-quality-standards) · [適応品質ガイド](https://developer.android.com/develop/adaptive-apps/quality-guidelines/adaptive-app-quality)

アプリを更新する際は適用中の要件を確認し、ビルド変更時はversionCodeを増やす。提出したAABに対応するマッピングとチェックサムをバージョンごとに保管し、掲載文言・画像・申告を実装と照合する。

掲載要件に関する従来の公式資料の確認日は2026-11-29。STEP 12-6G-5で正式AAB・mapping.txtのチェックサム一致と、掲載素材14点の作業ツリー差分がないことを確認した。
