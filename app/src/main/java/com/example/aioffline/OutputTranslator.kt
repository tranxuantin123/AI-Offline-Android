package com.example.aioffline

/** Vietnamese for common Termux output: messages, column headers, and a short summary of listings. Offline and instant. */
internal object OutputTranslator {
    private val PHRASES: List<Pair<Regex, String>> = listOf(
        "No such file or directory" to "Không có tệp hoặc thư mục này",
        "Permission denied" to "Không có quyền truy cập",
        "command not found" to "Không tìm thấy lệnh (chưa cài hoặc gõ sai tên)",
        "Is a directory" to "Đây là thư mục, không phải tệp",
        "Not a directory" to "Đây không phải thư mục",
        "File exists" to "Tệp/thư mục đã tồn tại",
        "Directory not empty" to "Thư mục chưa rỗng",
        "Operation not permitted" to "Thao tác không được phép",
        "No space left on device" to "Hết dung lượng bộ nhớ",
        "Read-only file system" to "Ổ đĩa chỉ đọc, không ghi được",
        "missing operand" to "Thiếu tham số (cần thêm tên tệp/thư mục)",
        "invalid option" to "Tùy chọn không hợp lệ",
        "unrecognized option" to "Tùy chọn không được hỗ trợ",
        "cannot access" to "Không truy cập được",
        "cannot remove" to "Không xóa được",
        "Connection refused" to "Bị từ chối kết nối (dịch vụ chưa chạy)",
        "Could not resolve host" to "Không tìm thấy máy chủ (kiểm tra mạng hoặc địa chỉ)",
        "Network is unreachable" to "Không có mạng",
        "timed out" to "Hết thời gian chờ",
        "not a git repository" to "Thư mục này không phải kho Git",
        "Already up to date" to "Đã là mới nhất, không có gì thay đổi",
        "nothing to commit, working tree clean" to "Không có thay đổi nào cần commit",
        "Your branch is up to date" to "Nhánh đã khớp với GitHub",
        "Your branch is ahead of" to "Nhánh có commit chưa đẩy lên GitHub",
        "Your branch is behind" to "Nhánh cũ hơn GitHub, cần git pull",
        "Changes not staged for commit" to "Có tệp đã sửa nhưng chưa git add",
        "Untracked files" to "Có tệp mới Git chưa theo dõi",
        "Cloning into" to "Đang tải kho về",
        "Authentication failed" to "Đăng nhập thất bại (sai token/mật khẩu)",
        "Unable to locate package" to "Không tìm thấy gói (sai tên hoặc cần pkg update)",
        "is already the newest version" to "Gói đã là bản mới nhất",
        "newly installed" to "Tóm tắt cài đặt: số gói nâng cấp / cài mới / gỡ",
        "Reading package lists" to "Đang đọc danh sách gói",
        "Setting up" to "Đang cài đặt",
        "Successfully installed" to "Cài đặt thành công",
        "Requirement already satisfied" to "Đã cài từ trước",
        "Traceback (most recent call last)" to "Python báo lỗi; dòng cuối cho biết lỗi gì",
        "ModuleNotFoundError" to "Thiếu thư viện Python (cài bằng pip install)",
        "SyntaxError" to "Lỗi cú pháp trong mã",
        "IndentationError" to "Lỗi thụt lề trong mã Python",
        "Segmentation fault" to "Chương trình bị lỗi bộ nhớ và dừng",
        "Killed" to "Tiến trình bị hệ thống dừng (thường do hết RAM)",
        "Usage:" to "Hướng dẫn cách dùng lệnh",
        "Done" to "Xong",
        "BUILD SUCCESSFUL" to "Build thành công",
        "BUILD FAILED" to "Build thất bại; xem dòng có chữ error"
    ).map { (en, vi) -> Regex("\\b" + Regex.escape(en), RegexOption.IGNORE_CASE) to vi }

    private val HEADERS: List<Pair<Regex, String>> = listOf(
        Regex("^Filesystem\\s+Size\\s+Used\\s+Avail", RegexOption.MULTILINE) to "Cột: Ổ đĩa · Tổng · Đã dùng · Còn trống · % đã dùng · Gắn tại",
        Regex("^\\s+total\\s+used\\s+free", RegexOption.MULTILINE) to "Cột: Tổng · Đã dùng · Trống · Dùng chung · Đệm/cache · Còn dùng được",
        Regex("^\\s*(UID|USER)\\s+PID\\s+PPID", RegexOption.MULTILINE) to "Cột: Người dùng · Mã tiến trình (PID) · PID cha · … · Lệnh",
        Regex("^\\s*PID\\s+TTY", RegexOption.MULTILINE) to "Cột: Mã tiến trình · Thiết bị · Thời gian CPU · Lệnh"
    )
    private val LS_LINE = Regex("^([dlcbps-])[rwxsStT-]{9}[.+@]?\\s", RegexOption.MULTILINE)

    /** Short Vietnamese notes for [output]; empty when nothing is recognised. */
    fun translate(output: String): List<String> {
        if (output.isBlank()) return emptyList()
        val notes = mutableListOf<String>()
        val kinds = LS_LINE.findAll(output).map { it.groupValues[1] }.toList()
        if (kinds.size >= 2) {
            val dirs = kinds.count { it == "d" }; val links = kinds.count { it == "l" }
            notes += "Danh sách ${kinds.size} mục: $dirs thư mục, ${kinds.size - dirs - links} tệp" + (if (links > 0) ", $links liên kết" else "") + "."
            notes += "Cột: quyền (d = thư mục, r đọc, w ghi, x chạy) · số liên kết · chủ · nhóm · dung lượng · ngày sửa · tên."
        }
        HEADERS.forEach { (re, vi) -> if (re.containsMatchIn(output)) notes += vi }
        PHRASES.forEach { (re, vi) -> if (re.containsMatchIn(output)) notes += vi }
        Regex("No module named '([^']+)'").find(output)?.let { notes += "Cài thiếu: pip install ${it.groupValues[1].substringBefore('.')}" }
        return notes.distinct().take(6)
    }

    /** Asks the on-device model to put the output into Vietnamese, within the gateway's 2000-character limit. */
    fun aiPrompt(command: String, output: String): String {
        val tail = if (output.length > 1400) "…\n" + output.takeLast(1400) else output
        return "Dịch sang tiếng Việt, ngắn gọn, kết quả của lệnh Termux `${command.take(120)}` dưới đây. " +
            "Giữ nguyên tên tệp, đường dẫn, con số. Nếu là danh sách dài thì tóm tắt. Nếu có lỗi thì nói lỗi gì.\n```\n$tail\n```"
    }
}
