package tw.hoonsor.log;

import java.util.Calendar;

/**
 * 問題排查紀錄（hoonsor-kit android-logkit）的純邏輯測試：模組內附的 HLogTest.kt 改寫成本專案的測試方式
 * （沒有 Gradle／JUnit，用 main 自己計數；tests/run.sh 用 android.jar 當 classpath 編譯）。
 * 宣告在 tw.hoonsor.log 套件，才能測 package-private 的 stackText。只呼叫純 Java 的靜態方法，不碰 android.jar 的 stub。
 */
public class HLogTest {
    static int fails = 0, checks = 0;

    static void ok(boolean c, String m) { checks++; if (!c) { fails++; System.out.println("FAIL: " + m); } }

    static void eq(Object exp, Object act, String m) { ok(exp.equals(act), m + "：期望 " + exp + "，實際 " + act); }

    static String repeat(String s, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(s);
        return b.toString();
    }

    static void deep(int n) {
        if (n == 0) throw new IllegalStateException("boom");
        deep(n - 1);
    }

    public static void main(String[] a) {
        // ---------- 遮罩：身分證、手機、市話 ----------
        eq("身分證 A********* 結束", HLog.mask("身分證 A123456789 結束"), "身分證");
        eq("小寫 F*********", HLog.mask("小寫 f223456789"), "身分證小寫");
        eq("手機 09**-***-*** 與 09**-***-***", HLog.mask("手機 0912-345-678 與 +886 912 345 678"), "手機");
        eq("緊貼中文09**-***-***號", HLog.mask("緊貼中文0912345678號"), "手機緊貼中文");
        eq("市話 (0*)****-****", HLog.mask("市話 02-2345-6789"), "市話");
        eq("市話 (0*)****-****", HLog.mask("市話 (02)2345-6789"), "市話括號");

        // ---------- 遮罩：Email、金鑰 ----------
        eq("寄給 <email>", HLog.mask("寄給 someone.x@gmail.com"), "email");
        eq("Authorization: Bearer <已遮罩>", HLog.mask("Authorization: Bearer abcdefghijklmnop"), "Bearer");
        eq("key <金鑰已遮罩> ok", HLog.mask("key sk-abcdefghijklmnopqrstuvwxyz ok"), "sk- 金鑰");
        eq("url?api_key=<已遮罩>&x=1", HLog.mask("url?api_key=abcdef123456&x=1"), "api_key 參數");

        // ---------- 一般紀錄不動（含本 App 的媒體紀錄） ----------
        String s = "2026-12-05 07:00:01.234 I [main] Alarm: 排程 07:00，id 1263206401，音量 5 → 6，hotkey: abcdefgh";
        eq(s, HLog.mask(s), "一般紀錄不遮");
        eq("版本 v0.21.1（2101）", HLog.mask("版本 v0.21.1（2101）"), "版本號不遮");
        String media = "媒體掃描完成：照片 12345、影片 678，花 412 ms";
        eq(media, HLog.mask(media), "媒體掃描紀錄不遮");

        // ---------- formatLine ----------
        Calendar cal = Calendar.getInstance();
        cal.set(2026, 11, 5, 7, 0, 1);
        cal.set(Calendar.MILLISECOND, 234);
        eq("2026-12-05 07:00:01.234 W [main] Brief: 打給 09**-***-***",
                HLog.formatLine(cal.getTimeInMillis(), 'W', "main", "Brief", "打給 0912345678"), "formatLine");
        String huge = HLog.formatLine(0, 'I', "t", "x", repeat("字", HLog.MAX_MESSAGE + 10));
        ok(huge.contains("截斷，原長 " + (HLog.MAX_MESSAGE + 10) + " 字"), "超長訊息截斷");

        // ---------- 檔名 ----------
        eq("app.log", HLog.fileName(0), "fileName 0");
        eq("app.3.log", HLog.fileName(3), "fileName 3");
        Calendar d = Calendar.getInstance();
        d.set(2026, 11, 5, 7, 12);
        eq("PhotoBox-log-20261205-0712.txt", HLog.exportName("PhotoBox", d.getTime()), "exportName");
        eq("PhotoBox-LAB-log-20261205-0712.txt", HLog.exportName("PhotoBox-LAB", d.getTime()), "exportName LAB");
        ok(HLog.isExportName("PhotoBox-LAB-log-20261205-0712.txt"), "isExportName LAB");
        ok(!HLog.isExportName("../app.log"), "不開放 ../");
        ok(!HLog.isExportName("app.log"), "不開放 app.log");
        ok(!HLog.isExportName("x-log-20261205-0712.txt/../../a"), "不開放路徑穿越");
        ok(!HLog.isExportName(null), "null");

        // ---------- 大小與原因文字 ----------
        eq("512 B", HLog.sizeText(512), "sizeText B");
        eq("2 KB", HLog.sizeText(2048), "sizeText KB");
        eq("1.5 MB", HLog.sizeText(1572864), "sizeText MB");
        ok(HLog.reasonText(13).contains("OTHER"), "reasonText OTHER");
        ok(HLog.bucketText(45).contains("RESTRICTED"), "bucketText RESTRICTED");
        ok(HLog.reasonText(99).contains("99"), "reasonText 未知碼");

        // ---------- 例外堆疊有上限 ----------
        Throwable t = null;
        try { deep(100); } catch (Throwable e) { t = e; }
        String st = HLog.stackText(t);
        ok(st.startsWith("java.lang.IllegalStateException: boom"), "stackText 開頭");
        ok(st.contains("…（共"), "stackText 有截斷說明");
        ok(st.split("\n", -1).length <= 61, "stackText 最多 61 行");

        // ---------- 1.1.0 傳給 Claude ----------
        Calendar uc = Calendar.getInstance();
        uc.set(2026, 11, 6, 7, 31, 5);
        String un = HLog.uploadName("PhotoBox-LAB", uc.getTime());
        eq("PhotoBox-LAB-log-20261206-073105.txt", un, "uploadName 到秒");
        ok(HLog.isUploadName(un, "PhotoBox-LAB"), "isUploadName");
        ok(HLog.isUploadName("PhotoBox-LAB-log-20261206-073105 (1).txt", "PhotoBox-LAB"), "isUploadName 重名後綴");

        java.util.List<String> names = java.util.Arrays.asList(
                "PhotoBox-log-20261201-070000.txt", "PhotoBox-log-20261202-070000.txt", "PhotoBox-log-20261203-070000.txt",
                "PhotoBox-log-20261204-070000.txt", "PhotoBox-log-20261205-070000.txt", "PhotoBox-log-20261206-070000.txt",
                "PhotoBox-log-20261206-080000.txt",
                "PhotoBox-LAB-log-20261101-070000.txt",
                "PhotoBox-20261101-0700.zip",
                "PhotoBox-log-20261101-0700.txt",
                "VoiceHub-backup-20261101-0700.zip");
        eq(java.util.Arrays.asList("PhotoBox-log-20261202-070000.txt", "PhotoBox-log-20261201-070000.txt"),
                HLog.uploadsToDelete(names, "PhotoBox", 5), "只刪自己的舊上傳檔");
        eq(new java.util.ArrayList<String>(), HLog.uploadsToDelete(names, "PhotoBox-LAB", 5), "LAB 版不動別人的檔");

        long h = 60L * 60 * 1000;
        long now = 1000L * h;
        eq(HLog.REASON_DAILY, HLog.autoReason(now, 0, 0, false), "從沒上傳過");
        ok(HLog.autoReason(now, now - 2 * h, 0, false) == null, "2 小時前傳過");
        eq(HLog.REASON_DAILY, HLog.autoReason(now, now - 21 * h, 0, false), "超過 20 小時");
        eq(HLog.REASON_CRASH, HLog.autoReason(now, now - h, 0, true), "閃退優先");
        ok(HLog.autoReason(now, now - h, now - 60000, true) == null, "10 分鐘內閃退已傳過");
        eq(HLog.REASON_DAILY, HLog.autoReason(now, now + h, 0, false), "時鐘被調回去");
        ok(HLog.isAbnormalExit(4) && HLog.isAbnormalExit(5) && HLog.isAbnormalExit(6), "閃退／原生閃退／ANR");
        ok(!HLog.isAbnormalExit(13) && !HLog.isAbnormalExit(2) && !HLog.isAbnormalExit(10), "被系統殺不算閃退");
        eq("內部儲存空間/Dropsync/", HLog.treeLabel("primary:Dropsync"), "treeLabel");
        eq("內部儲存空間/", HLog.treeLabel("primary:"), "treeLabel 根");

        System.out.println("HLogTest：" + checks + " 項檢查，" + fails + " 項失敗");
        if (fails > 0) System.exit(1);
    }
}
