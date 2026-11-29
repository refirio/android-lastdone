# 最後にいつやった？ — Google Play申告資料

STEP 12-5C。公式資料の確認日 2026-11-29（JST）。本資料は初回公開時の申告方針、根拠、提出前の確認事項を記録する。掲載文言・素材・公開手順・成果物保管は[公開準備資料](GOOGLE_PLAY_PREPARATION.md)を参照。

## 対象と状態

| 項目 | 内容 |
|---|---|
| 対象 | Android Release、`org.refirio.lastdone`、1.0（versionCode 1） |
| SDK | minSdk 26、targetSdk 36、compileSdk 37.1（Gradle設定） |
| ビルド基準 | `main`／`106a1ef16d5f5b8c351cfd73a24f167e6e58b241` |
| 資料作成時の基準HEAD | `ea68a8d97dff48aa986851c739c466a8ba0c50b2`。ビルド基準との差分は掲載素材、制作・公開準備資料 |
| 公開用成果物 | `/Users/refirio/Documents/AndroidReleases/LastDone/1.0-build1/release/app-release.aab` |
| AAB SHA-256 | `642e5dfcea88db25fe044260a1d5121f8db8ade283d8bdc2712a263c3b3b722c` |
| 検証 | STEP 12-3Cで署名・構造・対応マッピングを確認済み。今回は保管済み `SHA256SUMS.txt` でAABとマッピングを再照合 |
| 公開方針 | 日本のみ、無料、13歳以上を対象。広告・課金・アカウントなし |
| Consoleの状態 | 申告の入力・提出・承認は未実施。質問票、分岐、プレビュー、審査結果は未確認 |

根拠は[仕様](SPEC.md)、[Android設計](ANDROID_DESIGN.md)、[公開準備資料](GOOGLE_PLAY_PREPARATION.md)、Releaseの実装・依存関係、署名済みAABから取得したマージ済みManifest、STEP 12-3C・12-5A・12-5Bの結果。

## 申告一覧

設問と回答は要約。Consoleで実際の文言と分岐を照合する。状態の「実装確認」は回答根拠が確認済みであることを示す。

| 項目 | 採用予定の回答・適用 | 根拠・状態 |
|---|---|---|
| データセーフティ | 収集なし・共有なし | 採用予定。OS標準バックアップ等の扱いに解釈上の留保あり。下記参照。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469) |
| 広告 | なし | 公開時の基本申告。アプリ内表示・広告SDK・WebViewなし。実装確認。[アプリの審査準備](https://support.google.com/googleplay/android-developer/answer/9859455) |
| 広告ID | 使用しない | 欄の表示を確認。Releaseに `AD_ID`、広告ID取得コード・SDKなし。実装確認。[広告ID](https://support.google.com/googleplay/android-developer/answer/6048248) |
| アプリへのアクセス／審査用アカウント | すべての機能にアクセス制限なし／不要 | 公開時の基本申告。ログイン、認証コード、課金、招待、アプリ内の地域・年齢による制限なし。日本のみの配信はストア設定。実装確認。[アプリの審査準備](https://support.google.com/googleplay/android-developer/answer/9859455) |
| アカウント作成／削除URL | なし／対象外 | アプリ内外にアプリ用アカウントの作成導線なし。作成がある場合に適用される削除URL要件は対象外。実装確認。[アカウント削除FAQ](https://support.google.com/googleplay/android-developer/answer/13327111) |
| アプリ内課金 | なし | 決済機能・購入SDKなし。無料設定と掲載内容を照合。実装確認。[デベロッパープログラムポリシー](https://support.google.com/googleplay/android-developer/answer/18265346) |
| 健康・医療 | 健康機能なし | 機能がなくても公開用申告に回答。健康データ取得、診断、服薬管理等なし。歯ブラシ交換は汎用記録の例。実装確認。[健康アプリ申告](https://support.google.com/googleplay/android-developer/answer/14738291) |
| 金融 | 金融機能なし | 機能がなくても公開用申告に回答。決済、送金、融資、投資等なし。実装確認。[金融機能申告](https://support.google.com/googleplay/android-developer/answer/13849271) |
| 政府関連 | 関係なし | 政府機関の公式性を表示せず、政府情報提供・行政手続なし。個人開発の公開方針に基づく。[政府関連申告](https://support.google.com/googleplay/android-developer/answer/9514050) |
| ニュース・雑誌 | 対象外 | 記事配信・集約なし、仕事効率化カテゴリ。詳細申告は対象アプリのみ。[ニュース・雑誌申告](https://support.google.com/googleplay/android-developer/answer/16189314) |
| 特別な権限・サービス | 対象外 | 該当する利用時に申告。FGS、全画面通知、バックグラウンド位置、写真・動画、全ファイル、SMS・通話履歴に関する権限なし。AccessibilityService・VpnServiceなし。実装確認。[権限ポリシー](https://support.google.com/googleplay/android-developer/answer/18265346) · [FGS・全画面通知](https://support.google.com/googleplay/android-developer/answer/13392821) · [VPN](https://support.google.com/googleplay/android-developer/answer/12564964) |
| プライバシーポリシー | 既存URLを登録 | 公開時に必要。アプリ内のリンク先と一致。[公開ポリシー](https://refirio.org/page/privacypolicy) · [ユーザーデータポリシー](https://support.google.com/googleplay/android-developer/answer/10144311) |
| コンテンツレーティング | IARC質問票に回答 | 公開時の基本申告。機能別回答案は下記。日本向け結果は未確定。[コンテンツレーティング](https://support.google.com/googleplay/android-developer/answer/9859655) |
| ターゲットユーザー | 13～15歳、16～17歳、18歳以上 | ユーザー決定。Consoleの年齢欄と追加設問を確認。[対象年齢](https://support.google.com/googleplay/android-developer/answer/9867159) |

署名済みAABのマージ済みManifestの要求権限はAndroidXのアプリ固有の署名レベル権限1件。INTERNET・AD_IDなし。Roomの内部サービスはFGSではない。依存関係はAndroidX・Compose・Room・DataStore・Kotlin・ICU4J等。広告・分析・クラッシュ送信・認証・決済SDKは検出されなかった。確認は実装と公開用成果物の静的照合。

## データセーフティの回答案

| 設問 | 採用予定の回答 |
|---|---|
| ユーザーデータの収集／第三者へのデータ共有 | いいえ／いいえ |
| 収集データの種類／共有データの種類／収集目的 | 該当なし |
| 送信時の暗号化 | 該当なしの案。実際のフォーム分岐を確認 |
| データ削除依頼 | 開発者が保有するデータへの削除依頼は該当なしの案。端末内の削除機能との区別を含め、実際の設問を確認 |
| アカウント作成／アカウント削除URL | いいえ／該当なし |

### 端末内データと転送経路

- **Room**。アプリ専用領域の `databases/lastdone.db` に項目ID、名前、アイコン、メモ、並び順、作成日時、削除日時と、履歴ID、所属項目ID、実施日、履歴作成日時を保存。論理削除から168時間に達する前まで復元可能。期限後は起動・復帰時に完全削除。手動で項目を完全削除した場合も関連履歴を連動削除する。履歴の個別削除も利用できる。
- **DataStore**。アプリ専用領域の `files/datastore/recent_icons.preferences_pb` に最近使ったアイコンを最大10件保存。再利用で順序更新し、上限超過で古い候補を除く。項目削除後も候補は残る。個別消去のUIはない。
- **外部送信**。独自サーバー、同期、アカウント、広告、解析、クラッシュレポートの送信処理なし。メモのコピーは利用者が選択した文字をOSのクリップボードに置く操作で、アプリは送信先を指定しない。明示操作で予期できる転記として共有に加えない案。ポリシーリンクは固定URLのみで、項目や識別子の付加なし。
- **OS標準バックアップと直接端末間転送**。`allowBackup=true`。旧OS向けおよびAndroid 12以降向けのルールでDBとDataStoreを対象に指定している。設定や端末に応じてOSが利用者のバックアップ先または移行先へ転送する。アプリ・SDKに独自の送信処理はなく、開発者がバックアップを取得・閲覧する経路はない。アンインストールや項目削除後も、既存バックアップから復元される場合がある。[Auto Backup](https://developer.android.com/identity/data/autobackup)

Googleは収集をアプリから端末外への送信と定義する。この定義とOSが転送主体であることを根拠に、標準バックアップ・端末間転送は本アプリの収集・共有に含めない方針で進める。**この経路を直接規定したGoogle公式資料は確認できておらず、解釈上の留保がある。** 利用者が自分のDrive等へ直接アップロードするFAQや、E2EEの除外をこの構成にそのまま適用していない。バックアップ設定は維持する。[収集・共有の定義とFAQ](https://support.google.com/googleplay/android-developer/answer/10787469)

Consoleの説明と公開プレビューを確認し、対象範囲を判断できない場合は、正式提出前にGoogle Playサポートへの確認を検討する。問い合わせ文案は以下。送信は未実施。

> Android標準のAuto BackupとOS標準の直接端末間転送のみを有効にしています。RoomとDataStoreはバックアップ対象ですが、アプリ・同梱SDKに独自の外部送信処理はなく、開発者がバックアップを取得・閲覧する経路もありません。このクラウドバックアップと直接端末間転送を、データセーフティの「収集」または「共有」に含める必要がありますか？

## 対象年齢と未成年者関連要件

### ユーザー決定済みの設定

| Play Consoleの年齢層 | 選択 |
|---|---|
| 5歳以下 | 対象外 |
| 6～8歳 | 対象外 |
| 9～12歳 | 対象外 |
| 13～15歳 | 対象 |
| 16～17歳 | 対象 |
| 18歳以上 | 対象 |

家事、日用品の交換、定期メンテナンスを自分で管理する一般利用者を対象とし、中学生・高校生の利用も想定する。12歳以下は設計・宣伝の対象に含めない。対象年齢は開発者の設計・訴求範囲、IARCはコンテンツの適性評価、Playの年齢・保護者管理は配布・利用側の仕組みである。アプリ本体に年齢入力・年齢による機能制限はない。[対象年齢の説明](https://support.google.com/googleplay/android-developer/answer/9867159)

### 日本配信での判断

- **地域と適用範囲**。Googleは13～15歳と16～17歳も地域によって子どもに該当し得ると案内する。日本の民法上は18歳が成年年齢。これはPlayのファミリー判定や全ての個別規則の年齢境界を確定するものではない。日本のみでも一律免除とは判断せず、Consoleのファミリー関連分岐を確認する。[対象年齢と現地法](https://support.google.com/googleplay/android-developer/answer/9867159) · [法務省の成年年齢Q&A](https://www.moj.go.jp/MINJI/minji07_00238.html)
- **ファミリーポリシーが適用される場合**。年齢に適したコンテンツ、正確な申告、子どものデータ・識別子の扱い、SDK適合性を確認する。混在対象の広告や未承認SDKの扱い、交流機能での成人の操作・保護者向け管理には個別の条件がある。本版にはアプリ内広告・広告ID・課金・アカウント・交流・位置取得・独自収集がない。対象年齢の選択だけで、中立的な年齢画面、年齢による機能制限、保護者同意画面・保護者向け機能を一律に追加するという要件は確認されなかった。[ファミリーポリシー全文](https://support.google.com/googleplay/android-developer/answer/9893335)
- **年齢による利用制限・Age Signals**。賭博、出会い、ランダム・匿名チャットなどの年齢制限ポリシーの対象機能はない。Play Age Signalsは年齢に応じた体験を実装するための仕組み。日本向けの本構成で13～17歳を選ぶこと自体を理由とした導入義務は確認されなかった。[年齢制限付き機能](https://support.google.com/googleplay/android-developer/answer/16302250) · [Play Age Signals](https://developer.android.com/google/play/age-signals/overview)
- **同意とデータ**。個人情報保護委員会の案内は、本人同意が必要な場面で法定代理人等から同意を得る判断を、情報の種類と事業の性質等に応じて行うもの。Playの対象年齢設定だけで、本アプリに同意画面を設ける根拠とはならない。将来、未成年者に関する情報を開発者が取得・共有する機能を追加するときは、法令とPlay要件の両方を再確認する。[個人情報保護委員会Q&A](https://www.ppc.go.jp/all_faq_index/faq1-q1-62/)

## 広告・外部サイト・プライバシーポリシー

アプリ内に広告や広告表示用WebViewはない。利用者の操作で `ACTION_VIEW` に固定HTTPS URLだけを渡す。リンク先サイトはGoogle AdSenseとGoogle Analyticsの利用を公開ポリシーで明示している。サイトの広告・解析とアプリ内の広告・データ処理は区別する。広告申告は「なし」の案を維持する。

**外部リンク先はPlayポリシーの確認範囲に含まれる。** 提出前にポリシーページを実際に開き、ログイン不要で本文と問い合わせ先に到達できること、未成年者に不適切な表示や不適切な誘導がないことを確認する。サイト運営者にはAdSense等のサイト側ポリシーも別途適用される。広告の配信内容やサイト管理設定は今回の確認範囲外。外部ブラウザーで固定のプライバシーポリシーURLを開く構成について、13～17歳を含めるだけで広告・解析の停止や保護者ゲートを一律に求める規定は確認できなかった。具体的な問題が出た場合に対象を特定し、必要範囲の対応を判断する。[リンク先を含むポリシー適用範囲](https://support.google.com/googleplay/android-developer/answer/10146128) · [AdSenseの10代向け保護](https://support.google.com/adsense/answer/12171027)

STEP 12-5Aで公開本文、HTTPS疎通、アプリ内URLとの一致を確認済み。ポリシーはアプリ本体とWebサイトの扱い、OS標準のバックアップ・移行、削除・復元期限、問い合わせを説明している。現行方針を維持する。[公開プライバシーポリシー](https://refirio.org/page/privacypolicy)

## コンテンツレーティング

公開資料の評価観点に沿った案。IARC質問票の正確な設問・分岐はConsoleで確認する。

| 評価観点 | 回答案・根拠 |
|---|---|
| 種類 | 非ゲームの実用アプリ |
| アプリが提供する内容 | 暴力、性、差別、薬物・アルコール、ギャンブルなし |
| 交流・公開投稿 | なし。項目名・アイコン・メモの自由入力は利用者本人の記録用。他者の投稿の閲覧や送信機能はない。メモのコピーは利用者の操作でOSに渡すだけ |
| 位置情報共有・デジタル商品の購入 | なし |
| 無制限インターネットアクセス | なしの案。アプリ内ブラウザー・検索・任意URL入力はない。固定のポリシーリンクを外部ブラウザーで開く。外部リンク一般の設問があれば実態を回答 |

日本向けレーティングは質問票の結果を確認して確定する。iOS版の4+は参考値。iOSではSwiftDataとUserDefaultsを使用し、公開申告は収集なし。Androidの回答はGoogle Playの定義に基づく。[IARC質問票の案内](https://support.google.com/googleplay/android-developer/answer/9859655) · [ESRBの評価指標](https://www.esrb.org/ratings-guide/) · [iOS版の公開情報](https://apps.apple.com/jp/app/id6834817065)

## STEP 12-6の入稿・確認チェックリスト

- [ ] アプリのコンテンツの必須カード一覧を記録。広告、広告ID、アクセス、健康、金融、政府関連、プライバシーポリシーURL、その他表示項目を本資料と照合する。
- [ ] データセーフティの収集・共有、削除、暗号化、アカウントの分岐と公開プレビューを確認。標準バックアップ・移行に関する説明で判断できない場合は、正式提出前にサポート確認を検討する。
- [ ] IARCの実際の設問を確認して回答し、日本向け結果とインタラクティブ要素を確認。固定リンクの扱いに不明点があれば、正式提出前に該当設問を示して確認する。
- [ ] 対象年齢3枠を設定し、ファミリー・未成年者関連の追加設問と必要な対応を確認。リンク先の本文・表示を確認する。追加要件の適用や対応範囲が読めない場合は、正式提出前に日本のみの配信と実装事実を示して確認する。
- [ ] 開発者アカウントの状態、本番アクセス、Android開発者確認とパッケージ登録、表示されたアカウント単位の確認事項を確認する。取引業者ステータスは表示・適用範囲を確認し、アカウントの実態に即して回答する。既存個人アカウント向けの条件は実画面で照合する。
- [ ] 専用アップロード鍵の公開証明書を照合し、Play App Signingを設定。署名済みAABの受理、内部テスト配布、配布用署名とインストール・動作を確認する。
- [ ] 掲載画像の受け付けとプレビューを確認する。タブレット縦10:16は両枠で確認する。

[審査準備](https://support.google.com/googleplay/android-developer/answer/9859455) · [2026年10月の公式告知](https://support.google.com/googleplay/android-developer/answer/18100766) · [パッケージ登録](https://support.google.com/googleplay/android-developer/answer/16984799) · [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) · [内部テスト](https://support.google.com/googleplay/android-developer/answer/9845334)

## 将来の再確認

外部通信、広告・解析・クラッシュ送信SDK、認証・アカウント、独自同期、保存データ、バックアップ、削除方法、外部リンク・WebView、課金、特別な権限・サービス、交流・公開投稿、対象年齢・配信地域が変わった場合は、対応する申告とポリシーを見直す。Google Playの要件変更時も、配布中の版と提出予定版を照合する。根拠となる公式資料は各節に記載。確認日は2026-11-29（JST）。
