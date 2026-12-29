package com.haooz.chedule.i18n

internal object CampusStr {
    val portalSignIn = L("企业微信登录", "Sign in with WeCom")
    val portalSignInAgain = L("重新使用企业微信登录", "Sign in again with WeCom")
    val portalSignInHint = L("请用企业微信扫码或确认授权。成功后自动保存本机教务会话并返回校园生活。", "Use WeCom to scan or confirm. The academic session is saved locally and Campus Life reopens.")
    val portalLoading = L("正在打开学校智慧门户…", "Opening the school portal…")
    val portalOpenService = L("若未自动跳转，请点「业务系统」→「教务系统」。", "If needed, open Academic Affairs under Business Systems.")
    val portalFindingService = L("正在「业务系统」中查找教务系统…", "Looking for Academic Affairs in Business Systems…")
    val portalStalled = L("已点击教务系统，门户仍未跳转。请点右上角「返回门户」后再试。", "The portal did not open Academic Affairs. Tap Reopen portal and try again.")
    val portalGateway = L("正在等待学校完成跳转。若出现校方授权提示，请按页面提示操作。", "Waiting for the school to redirect. Follow any authorization prompts on the page.")
    val portalRedirecting = L("正在进入教务系统…", "Opening Academic Affairs…")
    val portalRetry = L("返回门户", "Reopen portal")
    val portalWrongPage = L("学校返回了独立登录页，无需填写教务密码。请返回门户，点「业务系统」→「教务系统」。", "The school returned a separate sign-in page. Reopen the portal and choose Business Systems → Academic Affairs.")
    val portalChecking = L("正在确认教务登录状态…", "Checking your academic session…")
    val portalUnavailable = L("未能验证教务会话。请确认已进入本科教务，或返回门户重试。", "Session not confirmed. Enter undergraduate Academic Affairs or reopen the portal.")
    val webLoginHint = L("请在学校页面完成登录。导入后自动验证，仅在本机保存教务会话。", "Sign in on the school website. Import to verify and save the session locally.")
    val webSessionSaved = L("本机已保存教务会话，重启后可复用。过期后请重新认证。", "Session saved locally across restarts. Sign in again when it expires.")
    val webLoginPending = L("请完成认证，进入教务系统后再导入", "Finish signing in and open the academic portal before importing.")
    val homework = L("学习通作业", "Chaoxing assignments")
    val homeworkHint = L("按当前课表查看各科作业和学习任务", "View assignments and learning tasks by course")
    val homeworkSelect = L("请选择课表中的课程，再打开学习通对应课程的作业列表。只读取你点选的页面，保存前可核对课程。", "Select a timetable course, then open its assignments in Chaoxing. Review the current page before saving.")
    val homeworkEmpty = L("当前课表还没有课程，请先更新课表。", "Update the current timetable to add courses first.")
    val homeworkRead = L("读取本页作业", "Read assignments")
    val homeworkOpen = L("打开学习通", "Open Chaoxing")
    val homeworkRemindersOn = L("作业通知已开启 · 点此关闭", "Assignment reminders on · Tap to disable")
    val homeworkRemindersOff = L("开启新作业和截止提醒", "Enable new assignment and due reminders")
    val homeworkReminderHint = L("新作业和登录失效会通知。未交作业提前 24 小时、6 小时、2 小时和 30 分钟提醒。仅有日期时，当天上午 9 点提醒（北京时间）。", "Get alerts for new work and expired sign-ins. Reminders at 24 h, 6 h, 2 h and 30 min before the deadline, or 9 AM on date-only tasks (Beijing time).")
    val studyConnect = L("登录学习通并开启自动同步", "Sign in and enable automatic sync")
    val studyStart = L("登录后点「开始同步」，只读取课程作业和状态。", "Sign in and tap Start sync to read courses and assignment status.")
    val studySync = L("开始同步", "Start sync")
    val studyNow = L("立即同步", "Sync now")
    val studyStop = L("暂停自动同步", "Pause sync")
    val studyAuto = L("自动同步已开启 · 有网络时约每两小时检查", "Auto-sync enabled · About every two hours when online")
    val studyLoading = L("正在读取「我学的课」…", "Reading your course list…")
    val studyProgress = L("正在同步 %d/%d · %s", "Syncing %d/%d · %s")
    val studyDone = L("已同步 %d 门课 · 匹配课表 %d 门", "%d courses synced · %d matched")
    val studyPartial = L("读到 %d/%d 门课的作业，部分列表不完整，已保留旧记录。", "Read %d/%d courses. Some lists were incomplete. Saved tasks retained.")
    val studyRetry = L("未识别到本学期的课程。可打开学习通查看「我学的课」后重试。", "Could not identify courses. Open My Courses and try again.")
    val studyOffline = L("连接超时或网络不可用，已保留上次结果。", "Connection unavailable. Saved tasks retained.")
    val studyUpdated = L("上次同步 %s", "Last sync %s")
    val studyOverdue = L("已逾期", "Overdue")
    val studyPending = L("待完成", "Pending")
    val studyDoneTab = L("已完成", "Done")
    val studyUnclear = L("状态待确认", "Check status")
    val studyEmpty = L("这里暂时没有作业", "No assignments here")
    val studyCourses = L("课程 · %d 门", "Courses · %d")
    val studyIndependent = L("学习通独立课程", "Chaoxing only")
    val studyMatched = L("已匹配课表", "Matched to timetable")
    val studyCount = L("%d 项待完成", "%d pending")
    val studyDue = L("%s 截止", "Due %s")
    val studyToday = L("作业待办 · %d 项", "Assignments · %d pending")
    val studyUndo = L("撤销本机完成标记", "Undo local completion")
    val studyLocal = L("本机已完成", "Done locally")
    val studyBrowseHint = L("点作业查看学习通原页，点课程可手动读取作业。", "Open an assignment in Chaoxing or tap a course for manual import.")
    val studyVerify = L("重新登录学习通", "Sign in to Chaoxing again")
    val studyUnlabelled = L("按课表开学日期筛选。未注明学期的课程会保留。", "Filtered by term start. Courses without term labels are kept.")
    val homeworkMarkDone = L("本机标为完成，停止提醒", "Mark done locally and stop reminders")
    val homeworkDenied = L("未获得通知权限。请在系统设置里允许应用发送通知，再开启作业提醒。", "Allow app notifications in system settings, then enable assignment reminders.")
    val homeworkLocate = L("打开作业", "Open assignments")
    val homeworkSteps = L("点课程名称，再点右上角「打开作业」", "Select your course, then open assignments")
    val homeworkLogin = L("请在学习通页面登录或重新验证。登录有效期内会自动复用。", "Sign in or verify again in Chaoxing. This device reuses your session while it is valid.")
    val homeworkOpening = L("正在打开作业，列表加载后可读取", "Opening assignments. Read the list once it loads.")
    val homeworkReady = L("已在作业页，点「读取本页作业」即可预览", "Read the current list to preview assignments.")
    val homeworkPick = L("请先点课程名称进入课程，再选择「作业」。", "Open your course first, then select Assignments.")
    val homeworkNone = L("当前页面未识别到作业。请先进入课程，再点右上角「打开作业」。已有记录已保留。", "No assignments found here. Enter a course and open assignments. Saved tasks are unchanged.")
    val homeworkSaved = L("已保存 %d 项学习任务", "%d learning tasks saved")
    val homeworkReview = L("请核对下方作业与课程。保存后会更新同一课程的同名作业，保留其他任务。", "Check the course and assignments. Saving updates matching tasks and keeps the others.")
    val homeworkSave = L("保存到该课程", "Save to course")
    val homeworkDelete = L("移除本地记录", "Remove local copy")
    val homeworkNoHost = L("当前平台不支持读取学习通作业。", "This platform cannot import Chaoxing assignments.")
    val title = L("校园生活", "Campus Life", "校園生活", "校園生活", "キャンパスライフ")
    val pull = L("下拉进入校园生活", "Pull down to open Campus Life", "下拉進入校園生活", "下拉進入校園生活", "下に引いてキャンパスライフを開く")
    val release = L("松开进入校园生活", "Release to open Campus Life", "放開進入校園生活", "放手進入校園生活", "指を離してキャンパスライフを開く")
    val open = L("进入校园生活", "Open Campus Life", "進入校園生活", "進入校園生活", "キャンパスライフを開く")
    val returnHome = L("返回首页", "Back to Home", "返回首頁", "返回首頁", "ホームに戻る")

    val school = L("学校登录", "School sign-in", "學校登入", "學校登入", "学校アカウントでログイン")
    val exams = L("考试安排", "Exam schedule", "考試安排", "考試安排", "試験日程")
    val grades = L("成绩查询", "Grades", "成績查詢", "成績查詢", "成績照会")
    val update = L("课表更新", "Timetable updates", "課表更新", "課表更新", "時間割の更新")
    val credits = L("学分查询", "Credits", "學分查詢", "學分查詢", "単位照会")
    val pickup = L("快递取件", "Parcel pickup", "快遞取件", "快遞取件", "荷物受け取り")
    val unavailable = L("暂未开放", "Coming soon", "尚未開放", "尚未開放", "準備中")
    val preview = L("功能预览", "Preview", "功能預覽", "功能預覽", "プレビュー")
    val examsHint = L("同步显示在「今日」和「课程表」", "Exams also appear in Today and Timetable.", "同步顯示在「今日」和「課程表」", "同步顯示在「今日」和「課程表」", "試験は「今日」と「時間割」にも表示されます")
    val gradesHint = L("按学期查看各科成绩", "View grades by term.", "按學期查看各科成績", "按學期查看各科成績", "学期ごとに成績を確認")
    val updateHint = L("同步教务系统的最新课表", "Sync your timetable with your school.", "同步教務系統的最新課表", "同步教務系統的最新課表", "学校の最新の時間割を同期")
    val creditsHint = L("查看已修和剩余学分", "Check earned and remaining credits.", "查看已修及剩餘學分", "查看已修及剩餘學分", "修得単位と残りを確認")
    val pickupHint = L("菜鸟 · 淘宝 · 拼多多身份码与待取", "Cainiao, Taobao & Pinduoduo codes", "菜鳥 · 淘寶 · 拼多多身分碼與待取", "菜鳥 · 淘寶 · 拼多多身份碼與待取", "菜鳥・タオバオ・ピンドゥオドゥオの受取コード")
    val pickupSectionCodes = L("取件身份码", "Pickup ID codes", "取件身分碼", "取件身份碼", "受取用コード")
    val pickupSectionPending = L("查看待取", "Pending parcels", "查看待取", "查看待取", "受取待ちの荷物")
    val pickupSectionShortcuts = L("桌面快捷入口", "Home screen shortcuts", "桌面捷徑入口", "桌面捷徑入口", "ホーム画面ショートカット")
    val pickupAndroidShortcutHint = L(
        "点击下方按钮可将对应入口固定到桌面；也支持添加「快递取件」桌面小组件，一键直达菜鸟、淘宝、拼多多。",
        "Tap a button below to pin a home screen shortcut, or add the Parcel pickup widget for one-tap access.",
        "點擊下方按鈕可將對應入口釘選到桌面；也支援新增「快遞取件」桌面小工具，一鍵直達菜鳥、淘寶、拼多多。",
        "點擊下方按鈕可將對應入口釘選到桌面；亦支援新增「快遞取件」桌面小工具，一鍵直達菜鳥、淘寶、拼多多。",
        "下のボタンからホーム画面にショートカットを追加できます。「荷物受け取り」ウィジェットも利用できます。",
    )
    val pickupIosShortcutHint = L(
        "可在 iPhone 主屏幕添加「快递取件」小组件一键打开；也可复制下方链接，在「快捷指令」App 中创建桌面图标或操作按钮。",
        "Add the Parcel pickup widget on your iPhone Home Screen, or copy a link below for Apple Shortcuts.",
        "可在 iPhone 主畫面新增「快遞取件」小工具一鍵開啟；也可複製下方連結，在「捷徑」App 中建立桌面圖示。",
        "可於 iPhone 主畫面新增「快遞取件」小工具一鍵開啟；亦可複製下方連結，於「捷徑」App 建立桌面圖示。",
        "iPhone のホーム画面に「荷物受け取り」ウィジェットを追加するか、下のリンクをコピーしてショートカット App で使えます。",
    )
    val pickupNoBridge = L(
        "当前平台暂不支持直达外部取件应用。",
        "Direct pickup launch is not available on this platform.",
        "目前平台暫不支援直達外部取件應用。",
        "目前平台暫不支援直達外部取件應用。",
        "このプラットフォームでは外部アプリを直接開けません。",
    )

    val academicTerm = L("%d-%d 第%d学期", "%d-%d Semester %d", "%d-%d 第%d學期", "%d-%d 第%d學期", "%d-%d 第%d学期")

    val now = L("正在", "Now", "正在", "正在", "現在")
    val ongoing = L("正在考试", "In progress", "正在考試", "正在考試", "試験中")
    val upcoming = L("待考", "Upcoming", "待考", "待考", "これからの試験")
    val empty = L("还没有考试安排", "No exams yet", "還沒有考試安排", "暫無考試安排", "試験の予定はありません")
    val addFirst = L("添加第一场考试", "Add your first exam", "新增第一場考試", "新增首場考試", "最初の試験を追加")
    val allEnded = L("暂无待考科目", "No upcoming exams", "暫無待考科目", "暫無待考科目", "今後の試験はありません")

    // 仅在卡片上标注类型与座位，编辑、保存仍使用原始科目和座位号。
    val examLabel = L("考试", "Exam", "考試", "考試", "試験")
    val examCardSeat = L("座位 %s", "Seat %s", "座位 %s", "座位 %s", "座席 %s")
    val examsToday = Lp(
        "今天有 %d 场考试", "%d exam today", "%d exams today",
        "今天有 %d 場考試", "今天有 %d 場考試", "今日の試験は%d件です",
    )

    // ── 考试编辑 ──
    val addExam = L("添加考试", "New exam", "新增考試", "新增考試", "試験を追加")
    val editExam = L("编辑考试", "Edit exam", "編輯考試", "編輯考試", "試験を編集")
    val deleteExam = L("删除考试", "Delete exam", "刪除考試", "刪除考試", "試験を削除")
    val subject = L("科目", "Subject", "科目", "科目", "科目")
    val room = L("考场", "Room", "考場", "試場", "試験会場")
    val seatNumber = L("座位号", "Seat no.", "座位號碼", "座位編號", "座席番号")
    val examColor = L("考试颜色", "Exam color", "考試顏色", "考試顏色", "試験の色")
    val examReminderAtStart = L("考试开始时", "At start time", "考試開始時", "考試開始時", "試験開始時")
    val enterSubject = L("请填写考试科目", "Enter the exam subject", "請填寫考試科目", "請填寫考試科目", "試験科目を入力してください")
    val examTimeError = L(
        "结束时间须晚于开始时间，且不能跨天",
        "Choose a later end time on the same day.",
        "結束時間須晚於開始時間，且不能跨日",
        "結束時間須晚於開始時間，且不能跨日",
        "終了時刻は同じ日の開始時刻より後にしてください"
    )
    val calendarPermissionRequired = L(
        "需要日历权限才能保存考试",
        "Allow calendar access to save this exam.",
        "需要日曆權限才能儲存考試",
        "需要日曆權限才能儲存考試",
        "試験の保存にはカレンダーへのアクセス権限が必要です"
    )

    // ── 学校登录 / 可下载功能包 ──
    val loginMethods = L("选择登录方式", "Choose a sign-in method", "選擇登入方式", "選擇登入方式", "ログイン方法を選択")
    val packIntro = L(
        "登录方式以功能包形式提供，下载后由应用读取使用",
        "Sign-in methods are downloadable packs read by the app.",
        "登入方式以功能包形式提供，下載後由應用讀取使用",
        "登入方式以功能包形式提供，下載後由應用讀取使用",
        "ログイン方法は機能パックとして提供され、アプリが読み込んで使用します"
    )
    val packRefresh = L("刷新列表", "Refresh", "重新整理列表", "重新整理列表", "一覧を更新")
    val packDownload = L("下载", "Download", "下載", "下載", "ダウンロード")
    val packDownloading = L("正在下载", "Downloading", "正在下載", "正在下載", "ダウンロード中")
    val packInstalled = L("已下载", "Downloaded", "已下載", "已下載", "ダウンロード済み")
    val packConfigured = L("已配置", "Configured", "已設定", "已設定", "設定済み")
    val packNotConfigured = L("待填写账号", "Account not set", "待填寫帳號", "待填寫帳號", "アカウント未設定")
    val packUninstall = L("删除适配", "Delete adapter", "刪除適配", "刪除適配", "アダプターを削除")
    val packVersion = L("版本 %s", "Version %s", "版本 %s", "版本 %s", "バージョン %s")
    val packMaintainer = L("贡献者：%s", "Contributor: %s", "貢獻者：%s", "貢獻者：%s", "提供者：%s")
    val packDebug = L("调试功能包", "Debug pack", "除錯功能包", "除錯功能包", "デバッグ用パック")
    val packDebugHint = L(
        "选择本地 JSON 功能包临时加载，重启应用后失效",
        "Load a local JSON pack for temporary debugging. It is discarded on restart.",
        "選擇本地 JSON 功能包暫時載入，重啟應用後失效",
        "選擇本地 JSON 功能包暫時載入，重啟應用後失效",
        "ローカルの JSON パックを一時的に読み込みます（再起動で消えます）",
    )
    val packDebugFailed = L("功能包解析失败：%s", "Invalid pack: %s", "功能包解析失敗：%s", "功能包解析失敗：%s", "パックの解析に失敗しました：%s")
    val packDebugActive = L("调试中", "Debug", "除錯中", "除錯中", "デバッグ中")
    val packLoadFailed = L("加载失败：%s", "Failed to load: %s", "載入失敗：%s", "載入失敗：%s", "読み込みに失敗しました：%s")
    val packDownloadFailed = L("下载失败：%s", "Download failed: %s", "下載失敗：%s", "下載失敗：%s", "ダウンロードに失敗しました：%s")
    val packUpdateSuccess = L("更新成功", "Updated", "更新成功", "更新成功", "更新しました")
    val packUpdateFailed = L("更新失败：%s", "Update failed: %s", "更新失敗：%s", "更新失敗：%s", "更新に失敗しました：%s")
    val packEmpty = L("暂无可用的登录方式", "No sign-in methods yet", "暫無可用的登入方式", "暫無可用的登入方式", "利用できるログイン方法はまだありません")
    val packEmptyHint = L(
        "联网刷新后显示可下载的校园功能包",
        "Refresh online to see downloadable campus packs.",
        "聯網重新整理後顯示可下載的校園功能包",
        "聯網重新整理後顯示可下載的校園功能包",
        "オンラインで更新すると、ダウンロード可能なキャンパスパックが表示されます"
    )
    val tabSchoolExclusive = L("学校专属", "School only", "學校專屬", "學校專屬", "学校専用")
    val tabGeneralTools = L("通用工具", "General tools", "通用工具", "通用工具", "汎用ツール")
    val packSearch = L("搜索登录方式", "Search sign-in methods", "搜尋登入方式", "搜尋登入方式", "ログイン方法を検索")
    val packSearchEmpty = L("没有匹配的登录方式", "No matching sign-in methods", "沒有符合的登入方式", "沒有符合的登入方式", "一致するログイン方法はありません")
    val packAccount = L("账号配置", "Account settings", "帳號設定", "帳號設定", "アカウント設定")
    val packKeepSecret = L(
        "已保存，留空沿用", "Saved, leave blank to keep", "已儲存，留空沿用", "已儲存，留空沿用", "保存済み（空欄ならそのまま）"
    )
    val packTest = L("测试", "Test", "測試", "測試", "テスト")
    val packTestIdle = L("尚未测试", "Not tested yet", "尚未測試", "尚未測試", "未テスト")
    val packTesting = L("登录测试中…", "Testing sign-in…", "登入測試中…", "登入測試中…", "ログインをテスト中…")
    val packTestOk = L("登录成功", "Signed in successfully", "登入成功", "登入成功", "ログインに成功しました")
    val packTestFailed = L("登录失败：%s", "Sign-in failed: %s", "登入失敗：%s", "登入失敗：%s", "ログインに失敗しました：%s")
    val packWorking = L("处理中…", "Working…", "處理中…", "處理中…", "処理中…")
    val packActionFailed = L("操作失败：%s", "Failed: %s", "操作失敗：%s", "操作失敗：%s", "失敗しました：%s")
    val recordsRefresh = L("刷新", "Refresh", "重新整理", "重新整理", "更新")
    val packSyncDone = L(
        "已同步 %1\$d 门课程", "Synced %1\$d courses", "已同步 %1\$d 門課程", "已同步 %1\$d 門課程", "%1\$d 件の授業を同期しました"
    )
    val packNoData = L("暂无数据", "No data", "暫無資料", "暫無資料", "データはありません")
    val packResultCount = L("共 %d 条", "%d items", "共 %d 條", "共 %d 條", "全 %d 件")
    val packMissingForService = L(
        "请先在「学校登录」中下载并配置支持该功能的功能包",
        "Download and configure a pack that supports this feature in School sign-in first.",
        "請先在「學校登入」中下載並設定支援此功能的機能包",
        "請先在「學校登入」中下載並設定支援此功能的機能包",
        "先に「学校アカウントでログイン」でこの機能に対応したパックを設定してください",
    )

    // ── 考试/成绩/学分自动拉取 ──
    val refreshExams = L("刷新考试安排", "Refresh exams", "重新整理考試安排", "重新整理考試安排", "試験日程を更新")
    val refreshGrades = L("刷新成绩", "Refresh grades", "重新整理成績", "重新整理成績", "成績を更新")
    val refreshFailed = L("刷新失败：%s", "Refresh failed: %s", "重新整理失敗：%s", "重新整理失敗：%s", "更新に失敗しました：%s")
    val gradesCount = L("共 %d 门课程", "%d courses", "共 %d 門課程", "共 %d 門課程", "全 %d 科目")
    val creditsEarnedOfTotal = L(
        "已获学分 %s / 修读 %s", "Earned %s / attempted %s",
        "已獲學分 %s / 修讀 %s", "已獲學分 %s / 修讀 %s", "修得単位 %s / 履修 %s",
    )
    val gradesAverage = L("平均 %s", "Avg %s", "平均 %s", "平均 %s", "平均 %s")
    val creditPreviewGraduation = L(
        "毕业学分 %s / %s", "Degree %s / %s",
        "畢業學分 %s / %s", "畢業學分 %s / %s", "卒業単位 %s / %s",
    )
    val creditPreviewPublic = L(
        "公选课 %s / %s", "Public electives %s / %s",
        "公選課 %s / %s", "公選課 %s / %s", "共通選択 %s / %s",
    )
    val creditPreviewGroup = L(
        "%1\$s %2\$s / %3\$s", "%1\$s %2\$s / %3\$s",
        "%1\$s %2\$s / %3\$s", "%1\$s %2\$s / %3\$s", "%1\$s %2\$s / %3\$s",
    )
    val creditsFailedCount = L("未通过 %d 门", "%d failed", "未通過 %d 門", "未通過 %d 門", "単位未修得 %d 件")
    val creditsValue = L("%s 学分", "%s credits", "%s 學分", "%s 學分", "%s 単位")
    val refreshCredits = L("刷新学分", "Refresh credits", "重新整理學分", "重新整理學分", "単位を更新")
    val examsUpdated = L("考试安排已更新", "Exam schedule updated", "考試安排已更新", "考試安排已更新", "試験日程を更新しました")
    val gradesUpdated = L("成绩已更新", "Grades updated", "成績已更新", "成績已更新", "成績を更新しました")
    val creditsUpdated = L("学分已更新", "Credits updated", "學分已更新", "學分已更新", "単位を更新しました")
    val creditRequirementSummary = L(
        "已修 %s / 要求 %s 学分", "Earned %s / required %s",
        "已修 %s / 要求 %s 學分", "已修 %s / 要求 %s 學分", "修得 %s / 必要 %s 単位",
    )
    val creditProgressValue = L(
        "%s / %s 学分", "%s / %s credits", "%s / %s 學分", "%s / %s 學分", "%s / %s 単位",
    )
    val creditsRemaining = L("还差 %s 学分", "%s credits left", "還差 %s 學分", "還差 %s 學分", "残り %s 単位")
    val creditsMet = L("已满足要求", "Requirement met", "已滿足要求", "已滿足要求", "要件を満たしています")
    val creditGroupGraduation = L("毕业学分要求", "Graduation requirements", "畢業學分要求", "畢業學分要求", "卒業単位要件")
    val creditGroupPublic = L("公选课学分要求", "Public elective requirements", "公選課學分要求", "公選課學分要求", "共通選択科目の要件")
    val updateRunning = L("正在自动更新课表…", "Updating timetable…", "正在自動更新課表…", "正在自動更新課表…", "時間割を自動更新中…")
    val updateNeedLogin = L(
        "请先登录教务系统，登录后会自动继续更新课表",
        "Sign in to the portal; the timetable will update automatically afterwards",
        "請先登入教務系統，登入後會自動繼續更新課表",
        "請先登入教務系統，登入後會自動繼續更新課表",
        "先に教務システムへログインしてください。ログイン後、時間割を自動で更新します",
    )
    val updateSuccess = L("课表已更新（%d 门课程）", "Timetable updated (%d courses)", "課表已更新（%d 門課程）", "課表已更新（%d 門課程）", "時間割を更新しました（%d 科目）")
    val updateIntervalTitle = L("自动更新频率", "Auto-update frequency", "自動更新頻率", "自動更新頻率", "自動更新の頻度")
    val updateSource = L("更新来源", "Update source", "更新來源", "更新來源", "更新元")
    val updateLastTime = L("上次更新", "Last updated", "上次更新", "上次更新", "前回の更新")
    val updateLastAt = L("上次更新 %s", "Last updated %s", "上次更新 %s", "上次更新 %s", "前回の更新 %s")
    val updateLastChanges = L("上次变化", "Last changes", "上次變化", "上次變化", "前回の変更")
    val updateNext = L("下次自动更新", "Next auto update", "下次自動更新", "下次自動更新", "次回の自動更新")
    val updateNever = L("尚未更新", "Never updated", "尚未更新", "尚未更新", "未更新")
    val updateNoChanges = L("与上次一致", "No changes", "與上次一致", "與上次一致", "変更なし")
    val updateChanges = L(
        "新增 %d · 移除 %d · 调整 %d", "Added %d · Removed %d · Changed %d",
        "新增 %d · 移除 %d · 調整 %d", "新增 %d · 移除 %d · 調整 %d", "追加 %d · 削除 %d · 変更 %d",
    )
    val updateCoursesTotal = L("当前共 %d 门课程", "%d courses in total", "目前共 %d 門課程", "目前共 %d 門課程", "現在 %d 科目")
    val updateManualMode = L("仅手动更新", "Manual only", "僅手動更新", "僅手動更新", "手動のみ")
    val updateNextPending = L("更新后开始计时", "Starts after first update", "更新後開始計時", "更新後開始計時", "初回更新後に開始")
    val updateNextAt = L("%s", "%s", "%s", "%s", "%s")
    val updateNow = L("立即更新", "Update now", "立即更新", "立即更新", "今すぐ更新")
    val updateTargetTitle = L("更新到课表", "Update to timetable", "更新到課表", "更新到課表", "更新先の時間割")
    val updateNoSourceTitle = L("尚未接入课表更新", "Timetable update not configured", "尚未接入課表更新", "尚未接入課表更新", "時間割更新が未設定")
    val updateNoSourceHint = L(
        "请先在「学校登录」中下载学校专属适配", "Download a school-exclusive adapter in School sign-in first.",
        "請先在「學校登入」中下載學校專屬適配", "請先在「學校登入」中下載學校專屬適配",
        "先に「学校アカウントでログイン」で学校専用アダプタをダウンロードしてください",
    )

    fun updateIntervalLabel(hours: Int): String {
        val label = when (hours) {
            0 -> L("仅手动", "Manual only", "僅手動", "僅手動", "手動のみ")
            6 -> L("每 6 小时", "Every 6 hours", "每 6 小時", "每 6 小時", "6 時間ごと")
            12 -> L("每 12 小时", "Every 12 hours", "每 12 小時", "每 12 小時", "12 時間ごと")
            24 -> L("每天", "Daily", "每天", "每天", "毎日")
            72 -> L("每 3 天", "Every 3 days", "每 3 天", "每 3 天", "3 日ごと")
            168 -> L("每周", "Weekly", "每週", "每週", "毎週")
            else -> L("每 %d 小时", "Every %d hours", "每 %d 小時", "每 %d 小時", "%d 時間ごと")
        }
        return label()
    }
    val packCookieFetch = L("前往获取", "Get Cookie", "前往取得", "前往取得", "取得する")
    val packCookieImport = L("导入", "Import", "匯入", "導入", "取り込む")
    val packCookieCaptureTitle = L("获取 Cookie", "Get Cookie", "取得 Cookie", "取得 Cookie", "Cookie を取得")
    val packCookieHint = L(
        "请先登录教务系统，完成后点击右下角「导入」",
        "Sign in to the academic system, then tap Import at bottom right",
        "請先登入教務系統，完成後點擊右下角「匯入」",
        "請先登入教務系統，完成後點擊右下角「導入」",
        "先に教務システムにログインし、完了後に右下の「取り込む」を押してください",
    )
    val packCookieEmpty = L(
        "未获取到 Cookie，请确认已登录教务系统",
        "No Cookie found. Make sure you are signed in.",
        "未取得 Cookie，請確認已登入教務系統",
        "未取得 Cookie，請確認已登入教務系統",
        "Cookie を取得できません。ログイン済みか確認してください",
    )
    val packCookieNoWeb = L(
        "当前设备不支持内嵌网页，无法自动获取 Cookie",
        "This device cannot open the embedded webpage to get Cookie",
        "目前裝置不支援內嵌網頁，無法自動取得 Cookie",
        "目前裝置不支援內嵌網頁，無法自動取得 Cookie",
        "この端末では内蔵 Web ページを開けません",
    )
    val packCookieNoUrl = L(
        "请先填写教务网址",
        "Enter the academic system URL first",
        "請先填寫教務網址",
        "請先填寫教務網址",
        "先に教務システムの URL を入力してください",
    )
    val packCookieDone = L("已填入 Cookie", "Cookie filled", "已填入 Cookie", "已填入 Cookie", "Cookie を入力しました")
    val packCookieLoading = L(
        "正在获取 Cookie…",
        "Getting Cookie…",
        "正在取得 Cookie…",
        "正在取得 Cookie…",
        "Cookie を取得中…",
    )

}
