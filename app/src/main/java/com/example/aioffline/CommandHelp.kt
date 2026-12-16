package com.example.aioffline

/** Offline Vietnamese explanations of common Termux commands, shown while typing in Terminal. */
internal object CommandHelp {
    private class Entry(val what: String, val flags: Map<String, String> = emptyMap(), val args: Map<String, String> = emptyMap())

    private fun e(what: String, flags: String = "", args: String = "") = Entry(what, pairs(flags), pairs(args))
    // "a=b|c=d" keeps the table short and readable.
    private fun pairs(s: String) = if (s.isEmpty()) emptyMap() else s.split('|').associate { it.substringBefore('=') to it.substringAfter('=') }

    private val DB: Map<String, Entry> = mapOf(
        "ls" to e("Liệt kê tệp và thư mục", "-l=dạng chi tiết: quyền (d = thư mục, r đọc, w ghi, x chạy), chủ, dung lượng, ngày sửa|-a=hiện cả tệp ẩn (tên bắt đầu bằng dấu chấm)|-h=dung lượng dễ đọc (K, M, G)|-R=liệt kê cả thư mục con|-t=xếp theo thời gian sửa|-S=xếp theo dung lượng|-1=mỗi dòng một tên"),
        "cd" to e("Chuyển thư mục làm việc", args = "..=lên thư mục cha|~=về thư mục nhà Termux|-=quay lại thư mục trước|/sdcard=bộ nhớ trong điện thoại (cần termux-setup-storage)|~/storage/downloads=thư mục Download"),
        "pwd" to e("In đường dẫn thư mục hiện tại"),
        "cat" to e("In nội dung tệp ra màn hình", "-n=đánh số dòng"),
        "less" to e("Xem tệp từng trang (cần tương tác, không dùng được ở đây; dùng cat hoặc head)"),
        "more" to e("Xem tệp từng trang (cần tương tác; dùng cat hoặc head)"),
        "head" to e("In các dòng đầu của tệp (mặc định 10)", "-n=số dòng muốn xem"),
        "tail" to e("In các dòng cuối của tệp (mặc định 10)", "-n=số dòng muốn xem|-f=theo dõi tệp liên tục (sẽ chạy đến khi hết giờ hoặc bấm dừng)"),
        "cp" to e("Sao chép tệp/thư mục: cp nguồn đích", "-r=sao chép cả thư mục|-i=hỏi trước khi ghi đè (cần tương tác)|-v=in tên từng tệp"),
        "mv" to e("Di chuyển hoặc đổi tên: mv nguồn đích (ghi đè nếu đích đã có)", "-i=hỏi trước khi ghi đè (cần tương tác)|-v=in tên từng tệp"),
        "rm" to e("XÓA tệp, không có thùng rác, không lấy lại được", "-r=xóa cả thư mục và mọi thứ bên trong|-f=không hỏi, bỏ qua lỗi|-i=hỏi từng tệp (cần tương tác)|-v=in tên tệp đã xóa"),
        "rmdir" to e("Xóa thư mục rỗng"),
        "mkdir" to e("Tạo thư mục mới", "-p=tạo cả các thư mục cha còn thiếu, không báo lỗi nếu đã có"),
        "touch" to e("Tạo tệp rỗng hoặc cập nhật thời gian sửa"),
        "echo" to e("In chữ ra màn hình; echo chữ > tệp để ghi đè tệp, >> để ghi thêm"),
        "printf" to e("In chữ có định dạng"),
        "find" to e("Tìm tệp theo tên/kiểu trong thư mục", "-name=tìm theo tên, vd -name '*.kt'|-type=f là tệp, d là thư mục|-iname=tên không phân biệt hoa thường"),
        "grep" to e("Tìm dòng có chứa chữ trong tệp", "-r=tìm trong cả thư mục|-i=không phân biệt hoa thường|-n=hiện số dòng|-v=lấy dòng KHÔNG chứa|-l=chỉ hiện tên tệp"),
        "wc" to e("Đếm dòng, từ, ký tự", "-l=chỉ đếm dòng"),
        "sort" to e("Sắp xếp các dòng", "-r=đảo ngược|-n=theo số"),
        "du" to e("Dung lượng thư mục/tệp", "-h=dễ đọc|-s=chỉ tổng|-d=độ sâu thư mục con"),
        "df" to e("Dung lượng ổ đĩa còn trống", "-h=dễ đọc (G, M)"),
        "free" to e("Bộ nhớ RAM đã dùng/còn trống", "-h=dễ đọc|-m=đơn vị MB"),
        "top" to e("Theo dõi tiến trình (cần tương tác, không dùng được ở đây; dùng ps)"),
        "htop" to e("Theo dõi tiến trình (cần tương tác; dùng ps)"),
        "ps" to e("Liệt kê tiến trình đang chạy", "-e=mọi tiến trình|-f=chi tiết"),
        "kill" to e("Dừng tiến trình theo số PID", "-9=buộc dừng ngay"),
        "pkill" to e("Dừng tiến trình theo tên", "-f=so khớp cả dòng lệnh"),
        "pkg" to e("Quản lý gói của Termux", "-y=tự đồng ý", "install=cài gói (thêm -y)|uninstall=gỡ gói|update=cập nhật danh sách gói|upgrade=nâng cấp mọi gói (thêm -y)|search=tìm gói|list-installed=liệt kê gói đã cài|show=thông tin gói"),
        "apt" to e("Quản lý gói (giống pkg)", "-y=tự đồng ý", "install=cài gói|remove=gỡ gói|update=cập nhật danh sách|upgrade=nâng cấp|list=liệt kê|search=tìm gói"),
        "git" to e("Quản lý mã nguồn bằng Git", args = "clone=tải kho về máy|pull=lấy thay đổi mới từ GitHub|push=đẩy commit lên GitHub|status=xem tệp đã sửa|add=chọn tệp để commit|commit=lưu thay đổi (-m \"lời nhắn\")|log=lịch sử commit (thêm --oneline cho gọn)|diff=xem khác biệt|checkout=chuyển nhánh/khôi phục tệp|switch=chuyển nhánh|branch=liệt kê/tạo nhánh|fetch=tải thông tin mới, chưa gộp|stash=cất tạm thay đổi|remote=xem kho từ xa (-v)|reset=quay lại commit cũ (--hard xóa thay đổi)"),
        "python" to e("Chạy Python: python tệp.py (gõ python không kèm tệp sẽ cần tương tác)", "-m=chạy module, vd -m pip|-c=chạy một đoạn lệnh ngắn|--version=xem phiên bản"),
        "python3" to e("Chạy Python 3: python3 tệp.py", "-m=chạy module|-c=chạy đoạn lệnh ngắn|--version=xem phiên bản"),
        "pip" to e("Cài thư viện Python", args = "install=cài thư viện|uninstall=gỡ (thêm -y)|list=liệt kê|show=thông tin thư viện"),
        "node" to e("Chạy JavaScript: node tệp.js", "--version=xem phiên bản"),
        "npm" to e("Quản lý gói Node.js", args = "install=cài gói (i)|i=cài gói|run=chạy script trong package.json|start=chạy ứng dụng|test=chạy kiểm thử|init=tạo package.json (thêm -y)"),
        "curl" to e("Tải/gửi dữ liệu qua mạng", "-O=lưu với tên gốc|-o=lưu với tên chỉ định|-L=đi theo chuyển hướng|-s=im lặng|-I=chỉ xem tiêu đề"),
        "wget" to e("Tải tệp từ mạng", "-O=lưu với tên chỉ định|-q=im lặng"),
        "ping" to e("Kiểm tra kết nối tới máy khác", "-c=số lần gửi (nên dùng, vd -c 4)"),
        "tar" to e("Nén/giải nén .tar, .tar.gz", "-x=giải nén|-c=tạo tệp nén|-z=dạng gzip (.gz)|-v=in tên tệp|-f=tên tệp nén (đặt cuối nhóm)|-t=xem bên trong"),
        "unzip" to e("Giải nén tệp .zip", "-l=xem bên trong|-d=thư mục đích|-o=ghi đè không hỏi"),
        "zip" to e("Nén thành .zip", "-r=nén cả thư mục"),
        "chmod" to e("Đổi quyền tệp", args = "+x=cho phép chạy tệp (script)|755=chủ: đọc/ghi/chạy, người khác: đọc/chạy|644=chủ: đọc/ghi, người khác: đọc"),
        "ln" to e("Tạo liên kết tới tệp", "-s=liên kết mềm (shortcut)"),
        "which" to e("Cho biết lệnh nằm ở đâu"),
        "whoami" to e("Tên người dùng hiện tại"),
        "date" to e("Ngày giờ hiện tại"),
        "uname" to e("Thông tin hệ điều hành", "-a=đầy đủ|-m=kiến trúc CPU"),
        "history" to e("Lịch sử lệnh của shell (ở đây mỗi lệnh chạy riêng; dùng nút ↑)"),
        "clear" to e("Xóa màn hình Terminal"),
        "export" to e("Đặt biến môi trường, vd export TEN=giatri (được giữ cho các lệnh sau)"),
        "env" to e("Liệt kê biến môi trường"),
        "unset" to e("Xóa biến môi trường"),
        "bash" to e("Chạy script bash: bash tệp.sh"),
        "sh" to e("Chạy script shell: sh tệp.sh"),
        "nano" to e("Trình sửa tệp (cần tương tác, không dùng được ở đây; dùng Termux)"),
        "vim" to e("Trình sửa tệp (cần tương tác, không dùng được ở đây; dùng Termux)"),
        "vi" to e("Trình sửa tệp (cần tương tác; dùng Termux)"),
        "ssh" to e("Đăng nhập máy khác (thường cần nhập mật khẩu: dùng Termux)"),
        "sudo" to e("Termux không có sudo: bỏ chữ sudo đi"),
        "termux-setup-storage" to e("Cho Termux quyền đọc bộ nhớ điện thoại (tạo ~/storage); cần bấm Cho phép trên màn hình"),
        "termux-open" to e("Mở tệp/đường link bằng ứng dụng khác"),
        "termux-info" to e("Thông tin Termux và điện thoại"),
        "ai-on" to e("Bật cổng AI của app (chạy trong Termux, không chạy ở đây)"),
        "gradle" to e("Build dự án Android/Java", args = "build=build và kiểm thử|assembleDebug=tạo APK debug|test=chạy kiểm thử|clean=xóa kết quả build cũ"),
        "./gradlew" to e("Build dự án bằng Gradle wrapper của dự án", args = "build=build và kiểm thử|assembleDebug=tạo APK debug|test=chạy kiểm thử|clean=xóa kết quả build cũ")
    )

    private val SEPARATORS = Regex("\\s*(?:&&|\\|\\||;|\\|)\\s*")

    /** Explanation lines for what is typed: each command in a chain, its flags and its first argument. Empty when unknown. */
    fun explain(input: String): List<String> {
        val lines = mutableListOf<String>()
        for (segment in input.lineSequence().first().split(SEPARATORS).filter { it.isNotBlank() }.take(3)) {
            val words = segment.trim().split(Regex("\\s+"))
            val name = words.first()
            val entry = DB[name] ?: continue
            lines += "$name — ${entry.what}"
            val first = words.drop(1).firstOrNull { !it.startsWith("-") }
            first?.let { a -> entry.args[a]?.let { lines += "  $a: $it" } }
            for (w in words.drop(1).filter { it.startsWith("-") && it.length > 1 }) {
                val whole = entry.flags[w.substringBefore('=')]
                when {
                    whole != null -> lines += "  $w: $whole"
                    !w.startsWith("--") -> w.drop(1).forEach { ch -> entry.flags["-$ch"]?.let { lines += "  -$ch: $it" } }
                }
            }
        }
        return lines.distinct().take(8)
    }

    fun isKnown(input: String) = explain(input).isNotEmpty()

    /** The command menu: everyday commands by group, each with a short explanation. */
    val CATALOG: List<Pair<String, List<Pair<String, String>>>> = listOf(
        "Tệp và thư mục" to listOf(
            "ls -la" to "Liệt kê mọi tệp, kể cả tệp ẩn, dạng chi tiết",
            "pwd" to "Đang ở thư mục nào",
            "cd ~" to "Về thư mục nhà",
            "cd .." to "Lên thư mục cha",
            "mkdir -p du-an" to "Tạo thư mục du-an",
            "cat tep.txt" to "Xem nội dung tệp",
            "head -n 20 tep.txt" to "Xem 20 dòng đầu",
            "tail -n 50 tep.txt" to "Xem 50 dòng cuối (hợp để đọc log lỗi)",
            "cp -r nguon dich" to "Sao chép tệp/thư mục",
            "mv ten-cu ten-moi" to "Đổi tên hoặc di chuyển",
            "rm tep.txt" to "Xóa tệp (không lấy lại được)",
            "find . -name '*.kt'" to "Tìm tệp theo tên",
            "grep -rn \"chu can tim\" ." to "Tìm chữ trong mọi tệp"
        ),
        "Bộ nhớ điện thoại" to listOf(
            "termux-setup-storage" to "Cho Termux đọc bộ nhớ (làm 1 lần)",
            "ls ~/storage/downloads" to "Xem thư mục Download",
            "du -sh ~/storage/downloads" to "Dung lượng thư mục Download",
            "df -h" to "Dung lượng còn trống"
        ),
        "Gói phần mềm" to listOf(
            "pkg update" to "Cập nhật danh sách gói",
            "pkg upgrade -y" to "Nâng cấp mọi gói",
            "pkg install -y git" to "Cài git (thay git bằng gói khác)",
            "pkg search python" to "Tìm gói theo tên",
            "pkg list-installed" to "Các gói đã cài",
            "pip install requests" to "Cài thư viện Python"
        ),
        "Git và mã nguồn" to listOf(
            "git status" to "Tệp nào đã sửa",
            "git pull" to "Lấy thay đổi mới từ GitHub",
            "git log --oneline -10" to "10 commit gần nhất",
            "git diff" to "Xem thay đổi chưa commit",
            "git clone https://github.com/tranxuantin123/AI-Offline-Android" to "Tải kho dự án về máy"
        ),
        "Hệ thống" to listOf(
            "free -h" to "RAM đã dùng/còn trống",
            "ps -ef" to "Tiến trình đang chạy",
            "uname -a" to "Thông tin hệ điều hành",
            "termux-info" to "Thông tin Termux",
            "date" to "Ngày giờ hiện tại"
        ),
        "Mạng" to listOf(
            "ping -c 4 google.com" to "Kiểm tra mạng",
            "curl -I https://github.com" to "Kiểm tra truy cập trang web"
        )
    )
}
