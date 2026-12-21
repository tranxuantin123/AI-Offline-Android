# Bàn giao Claude → GPT / phiên sau — cập nhật 21/12/2026 (tối)

## Bản hiện tại: A05.57 (nhánh `claude/ui-chatgpt-20261216`) — TESTED, GIT-VERIFIED
- Gồm toàn bộ A05.56 (mục dưới), cộng phần sửa gốc lỗi kiểm thử chập chờn "Index 1, size 1" (CI run 38, run 41 lần 1).
- Nguyên nhân: trong kiểm thử, thư viện Compose 1.6.5 chạy coroutine giao diện bằng UnconfinedTestDispatcher. Sau withContext(IO), phần còn lại chạy tiếp trên luồng IO và đổi danh sách tin nhắn đúng lúc luồng chính đang đo. Bộ ghi tạm đếm được 296 lần đổi trạng thái từ luồng nền.
- Sửa:
  - rememberMainScope() / MainEffect (ui/MainThread.kt): coroutine giao diện luôn chạy trên luồng chính, như trên điện thoại.
  - Chữ "Đang vẽ…" khi AI trong máy vẽ đi qua partial() (luồng chính).
- TESTED:
  - bộ ghi sau sửa: 0 lần đổi từ luồng nền;
  - uiTest 295/295;
  - debug 295/295 với cổng Termux thật;
  - Gemma thật trong app: chào 12 giây, game rắn Python 5 phút 55 giây.
- GIT-VERIFIED: CI run 42 (42a3399) đạt ngay lần đầu, APK sha 3460fded…, chứng chỉ a420f913…, 1.3-a05.57, có libaxt_qwen.so. Chưa LIVE. Chức năng với Tín không đổi so với A05.56.
- Tín: cài 1.3-a05.57 (Cài đặt → Cập nhật ứng dụng), thử "python" và "Làm game rắn săn mồi", gửi ảnh kết quả và màn Cài đặt phần mô hình.
- Chi tiết: PROGRESS.md mục "21/12 (tối): A05.57".

## A05.56 (nhánh `claude/ui-chatgpt-20261216`) — TESTED, GIT-VERIFIED
- Ảnh 07:48 (A05.55): "lại" → Gemma trả lời 42 giây (LIVE-VERIFIED A05.55 đã cài). "python" → Android dừng app (tín hiệu 9), RAM trống lúc bắt đầu 8.383 MB, AI chưa viết gì. Cả 3 lần bị đóng đều là lượt lập trình.
- Ảnh 19:29 (Cài đặt): ô Trò chuyện Gemma 4 · 4.64 GiB; ô Lập trình Qwen3.5 · 6.95 GiB (9B Q6_K).
- Nguyên nhân: quy tắc cũ nạp mô hình khi cỡ tệp ≤ RAM trống - 1 GB, nên 9B Q6_K (7.117 MB) được nạp với 8.383 MB trống. Mô hình này đọc gần hết tệp mỗi token, cộng 0,6 GB ngữ cảnh, nên Android dừng app.
- Sửa:
  - App đọc bảng tensor GGUF để biết mỗi mô hình thật sự cần bao nhiêu RAM. Gemma 4 E4B: 2.883 MB trọng số mỗi token + 600 MB.
  - Mô hình được hỏi tới chỉ chạy khi RAM trống ≥ lượng cần + 3 GB; không thì dùng mô hình nhẹ hơn (như cũ, chừa 1 GB).
  - Khi AI chạy, app ghi mô hình nào, đang làm gì, RAM trống. Nếu Android đóng app, lần mở sau tin nhắn nói rõ mô hình đó. Mô hình đó chỉ được chọn lại khi RAM trống hơn lúc bị đóng 2 GB, trừ khi là mô hình duy nhất.
  - Cài đặt hiện "Cần khoảng … MB RAM khi chạy" cho từng mô hình và nút "Dùng lại".
- TESTED: uiTest 295/295 (22 bỏ qua có chủ đích), debug 295/295 với cổng Termux thật (CodeEdit 6, ProjectAgent 10, Terminal 4, TerminalAgent 3).
- GIT-VERIFIED CI run 41 (bbfa716; lần 1 trượt bài chập chờn ResearchGameUiTest, chạy lại đạt), APK sha 58d43d28…, chứng chỉ a420f913…, 1.3-a05.56, có libaxt_qwen.so. Chưa LIVE.
- Dự kiến trên máy Tín: với RAM trống ~8,4 GB, câu lập trình và Xưởng game dùng Gemma; bản 9B chỉ chạy khi RAM trống khoảng 10 GB trở lên. Cần Tín cài và thử "python", "Làm game rắn săn mồi".
- Chi tiết: PROGRESS.md mục "21/12: ảnh 07:48 và 19:29".

## A05.55 (nhánh `claude/ui-chatgpt-20261216`) — TESTED, GIT-VERIFIED
- GIT-VERIFIED CI run 40 (af3ab61), APK sha 46fcd7e3…, chứng chỉ a420f913…, 1.3-a05.55. Chưa LIVE.
- Ảnh 07:12: nhật ký A05.54 bắt được lý do: Android dừng app (tín hiệu 9) khi app đang mở, khoảng 1 phút sau khi gửi yêu cầu, đúng lúc nạp mô hình.
- Nguyên nhân: llama.cpp đọc ngay cả tệp 4,7 GB vào RAM (MAP_POPULATE + WILLNEED), trong đó có bảng 1,8 GB mà mỗi token chỉ đọc 1 dòng.
- Sửa: libaxt_qwen.so bọc mmap/posix_madvise (-Wl,--wrap), tệp được đọc dần khi dùng. Đo trên máy chủ: 4.757 → 2.962 MB; kết quả giống hệt; tốc độ như cũ.
- Tin nhắn khôi phục hiện thêm RAM trống lúc bắt đầu và lúc lưu cuối.
- Tín: cài 1.3-a05.55, thử lại "Làm game rắn săn mồi". Nếu app vẫn bị đóng thì gửi ảnh tin nhắn "App bị đóng…" (nay có cả số RAM trống).

## A05.54 (nhánh `claude/ui-chatgpt-20261216`) — TESTED, GIT-VERIFIED
- GIT-VERIFIED CI run 39 (b32c9cf), APK sha 76d819f8…, chứng chỉ a420f913…, 1.3-a05.54. Chưa LIVE.
- Ảnh 06:41 của Tín: app văng khi Gemma viết game, mất đoạn chat. Chưa rõ nguyên nhân (chưa có nhật ký từ điện thoại; chi tiết đo đạc và nghi vấn ở cuối PROGRESS.md).
- Nay phần AI đang viết được lưu 5 giây một lần. Nếu app bị đóng, lần mở sau phần đó hiện lại trong chat, kèm lý do Android ghi và chỗ lỗi (lỗi Java, lỗi C++, treo). Chữ AI đang viết được cập nhật trên luồng giao diện.
- Tín: cài 1.3-a05.54, thử lại "Làm game rắn săn mồi" và để màn hình mở. Nếu app lại văng thì mở lại app, chụp tin nhắn "App bị đóng khi AI đang làm việc… Lý do: …" gửi Claude.
- Bước tiếp theo tuỳ lý do:
  - thiếu bộ nhớ → giảm bộ nhớ (lượng tử hoá bộ nhớ đệm ngữ cảnh, ngữ cảnh nhỏ hơn khi viết game);
  - lỗi C++ hoặc lỗi Java → sửa đúng chỗ lỗi được ghi.

## A05.53 (nhánh `claude/ui-chatgpt-20261216`) — TESTED, GIT-VERIFIED
- Game có lỗi cú pháp do thiếu hoặc thừa một dấu ngoặc (như game web dựng từ Python của Gemma thật, lỗi dòng 152): app tự thử thêm/bỏ một dấu } ) ] quanh dòng lỗi, chạy thử từng cách trong sandbox, giữ cách chạy được và báo "App đã tự sửa (một dấu ngoặc), không cần AI." Không được thì AI sửa như cũ.
- Kiểm trên đúng game lỗi thật: cách đầu tiên sửa được, game chạy tốt trong Chromium. Robolectric không chạy JavaScript nên cần thử trên điện thoại.
- Cách thử: Chat "Code game rắn săn mồi bằng Python", rồi "chạy thử". Nếu game có lỗi ngoặc, sẽ thấy tin nhắn app tự sửa, rồi game chơi được.
- TESTED: uiTest 279/279, debug 279/279, cổng Termux thật đạt. GIT-VERIFIED CI run 38 (a8b9665), APK sha d9f1a649…, chứng chỉ a420f913…, 1.3-a05.53. Chưa LIVE.
- Tín cài 1.3-a05.53 qua Cài đặt → Cập nhật ứng dụng, rồi thử theo các bước của A05.51/A05.52 bên dưới và bước trên.
- CI run 38 lần đầu trượt vì bài chập chờn LearnChatUiTest.theAiStudiesOnTheWebAndUsesItsNotes (có từ trước), chạy lại thì đạt; nên sửa gốc ở bản sau.
- Còn lại: lời nhắc "vật phải có hướng đi lúc bắt đầu"; bộ chạy mã (Python…).

## A05.52 (nhánh `claude/ui-chatgpt-20261216`)
- A05.51 (mục dưới) cộng một sửa nhỏ: game Gemma thật viết dài 13.940 ký tự, sát giới hạn 14.000 cũ; nay giới hạn 16.000 để game dài không bị bắt sửa vô ích. Thử trọn luồng trong app bằng Gemma thật: tạo game rắn rồi "cho rắn chạy chậm hơn" đều đạt, game chạy được trong Chromium.
- TESTED: uiTest 278/278, debug 278/278, cổng Termux thật đạt. GIT-VERIFIED CI run 37 (013e152), APK sha ed36e5fe…, chứng chỉ a420f913…, 1.3-a05.52. Chưa LIVE.
- Tín thử theo các bước của A05.51 bên dưới, cài bản 1.3-a05.52.
- Thử thêm bằng Gemma thật trong app (chi tiết cuối PROGRESS.md):
  - Chat "Code game rắn săn mồi bằng Python": trả lời trọn 149 dòng, mã chạy được (pygame, màn hình ảo).
  - Python rồi "chạy thử": app dựng lại thành game web 414 dòng, nhưng game có lỗi cú pháp (thiếu một "}"). Trên điện thoại app sẽ bắt lỗi và cho AI sửa 2 lần; thử với Gemma thật thì Gemma chưa sửa đúng chỗ, game sẽ lưu kèm "còn lỗi".
  - Vẽ "con kỳ lân": vẽ xong, không bị cắt, nhưng hình còn thô.
- Đề xuất A05.53 (chưa làm, chờ Tín): app tự sửa lỗi cú pháp đơn giản (thiếu ngoặc) bằng cách thử chèn dấu đóng và kiểm bằng WebView, không phụ thuộc AI (Gemma thật không tự sửa được, kể cả khi được chỉ vị trí ngoặc); lời nhắc tạo game dặn "lúc bắt đầu vật phải có hướng đi"; sau đó bộ chạy mã (Python…).

## A05.51 (nhánh `claude/ui-chatgpt-20261216`)
- Đêm 20/12, Tín đi ngủ và giao kiểm thử toàn bộ. Claude chạy Gemma 4 E4B thật (cùng tệp với Tín) trên bộ máy C++ của app ở máy phát triển, với lời nhắc thật của app. Tìm và sửa (chi tiết: PROGRESS.md mục A05.51):
  - Game mới luôn bị cắt: game rắn của Gemma dài 3.725 token (378 dòng), A05.50 chỉ cho 2048. Nay ngữ cảnh 8192, tối đa 6144 token mới; viết xong (đóng khối html) thì dừng ngay.
  - Sửa game và vòng tự sửa lỗi không chạy được với Gemma: lời nhắc (tệp đánh số dòng 3.300–5.600 token) cộng phần trả lời vượt ngữ cảnh 4096 cũ; app báo nhầm "Qwen chưa trả lời được". Nay đủ chỗ; quá dài thì báo rõ.
  - Chạy thử không thấy game thua ngay khi bắt đầu (rắn của Gemma đứng yên rồi tự cắn đuôi). Nay app bấm nút "Bắt đầu" và bắt lỗi này để AI sửa. Gemma thật sửa đúng.
  - Gemma viết EDIT không có ``` và kèm chỗ sửa lệch ngoặc. App nay đọc được kiểu này và bỏ chỗ sửa làm hỏng ngoặc.
  - Lỗi ẩn từ bản cũ: chạy thử báo lỗi giả "Identifier 'c' has already been declared" với game có biến `c`. Đã sửa.
  - Câu trả lời code dài chạm giới hạn: nay ghi rõ "còn dở". Tiêu đề Xưởng game không lặp chữ.
- TESTED: uiTest 278/278, debug 278/278, cổng Termux thật đạt, Gemma thật 3/3, game của Gemma chạy thử trong Chromium. GIT-VERIFIED CI run 36 (6b63894), APK sha 5393bb79…, chứng chỉ a420f913…, 1.3-a05.51. Chưa LIVE.
- Gợi ý cho Tín thử A05.51:
  1. Cài đặt → Cập nhật ứng dụng → cài 1.3-a05.51.
  2. Nhắn "Làm game rắn săn mồi". Máy phát triển mất khoảng 11 phút để viết và 3 phút để sửa; điện thoại có thể nhanh hoặc chậm hơn. Có thể thấy "Chạy thử thấy lỗi: Vừa bắt đầu…" rồi AI tự sửa. Cuối cùng là "Đã tạo game". Chạm Chơi thử.
  3. Nhắn "cho rắn chạy chậm hơn" để thử sửa game.
  4. Hỏi "Code game rắn săn mồi bằng Python": trả lời dài hơn trước; nếu chạm giới hạn, cuối câu ghi "còn dở".
- GPT sửa phần này: qwen_jni.cpp (CTX, MAX_NEW), EmbeddedModels.inferWhile (done, cut, TOO_LONG), GameStudio.kt (tokensFor, wholeFileDone, lineEdits, wellFormed, LOST_AT_ONCE, title), GameView.kt (GameSandbox: START, STEER, LOST). Chạy GameStudioTest, GemmaTest, EmbeddedModelGatewayTest; Gemma thật: NativeModelLiveTest, RealModelUiTest (cách dựng ghi trong tệp).

## A05.50 (nhánh `claude/ui-chatgpt-20261216`)
- Sửa hai lỗi trong ảnh 23:25–23:37 của Tín (chi tiết: PROGRESS.md mục A05.50).
  - Gemma 4 E4B không còn viết suy luận tiếng Anh và `<channel|>` ra chat. Nguyên nhân thật: lời nhắc A05.47 theo mẫu cũ (bản 31B) có sẵn kênh suy nghĩ rỗng; mẫu trong chính tệp E4B không có. Claude đã chạy Gemma E4B thật (cùng tệp với Tín) trên bộ máy C++ của app ở máy phát triển: lời nhắc cũ tái hiện đúng lỗi; lời nhắc mới trả lời ngay bằng tiếng Việt. App vẫn lọc phòng hờ nếu mô hình khác còn suy nghĩ.
  - Câu "tìm/tra GitHub … rồi làm game …" giờ chạy trọn: tra GitHub → viết game → chạy thử, tự sửa → lưu → ghi bài học → Báo cáo (nguồn, so sánh, kỹ thuật đã áp dụng kèm số dòng, kết quả chạy thử, số bài học). Câu chỉ tìm kho ("Tìm kho GitHub để làm game…") vẫn chỉ tìm như trước.
- TESTED: uiTest 268/268, debug 268/268, cổng Termux thật đạt, Gemma E4B thật 2/2. GIT-VERIFIED CI run 35 (649ec73), APK sha 8091ad68…, chứng chỉ a420f913…, 1.3-a05.50. Chưa LIVE.
- Gợi ý cho Tín thử A05.50:
  1. Cài đặt → Cập nhật ứng dụng → cài 1.3-a05.50.
  2. Hỏi Gemma "Xin chào, bạn là ai?" rồi "Code game rắn săn mồi bằng Python": phải trả lời ngay bằng tiếng Việt, không có đoạn tiếng Anh.
  3. Bật Internet và GitHub trong Quyền của AI, gửi lại câu nhập vai 2D lúc 23:25. App phải viết game, chạy thử rồi hiện "Báo cáo · game nhap-vai-2d". Nhắn "chạy thử" để chơi.
- GPT sửa phần này: EmbeddedModelGateway.kt (GemmaPrompt), GameStudio.kt (researchedGame, researchReport), `buildNewGame` trong MainActivity.kt. Chạy GemmaTest, GameStudioTest, ResearchGameUiTest; Gemma thật: NativeModelLiveTest (cách dựng ghi trong tệp).

## A05.49 (nhánh `claude/ui-chatgpt-20261216`)
- 20/12, ảnh 23:14 của Tín: màn Chơi thử trắng, bảng "Chơi lại" bị cắt ở mép trên. Nguyên nhân: game được nạp khi khung còn 0×0. Đã sửa: chỉ nạp khi khung có kích thước; bảng lỗi đè lên game thay vì đẩy game xuống.
  - TESTED 260/260. GIT-VERIFIED CI run 34 (57bfe4d), APK sha 5f954066…, chứng chỉ a420f913…, 1.3-a05.49. Chưa LIVE.
- Ảnh 23:25–23:37 (PROGRESS.md mục cuối): tra GitHub và Gemma 4 E4B chạy thật trên điện thoại. Hai lỗi:
  - Gemma in suy nghĩ tiếng Anh và `<channel|>` ra chat, câu trả lời bị cắt.
  - Yêu cầu "tra GitHub rồi viết game nhập vai" chỉ ra báo cáo GitHub, không viết game.
- Đã sửa trong A05.50 (mục trên). Tiếp theo A05.51: bộ chạy mã cách ly trong app (Tín quyết "cho nó chạy đc tất cả các loại mã, dung lượng không quan trọng"; Python, JavaScript, TypeScript, SQL, Lua trước; C/C++, Ruby, PHP sau).
- Gợi ý cho Tín thử A05.49: cài bản mới, mở game cũ bằng Chơi thử. Game phải hiện đủ, nền tối, nút ở dưới.

## A05.48 (nhánh `claude/ui-chatgpt-20261216`)
- 20/12, Tín gửi ảnh ChatGPT báo PR #9 đã xong. Claude hợp nhất PR #9 (b4ac69a), sửa thêm hai chỗ nhỏ, nâng bản 1.3-a05.48.
  - TESTED: 255/255 JVM, cổng thật 20/20, đọc API GitHub thật đạt. GIT-VERIFIED CI run 33 (254c300), APK sha 830100fa…, chứng chỉ a420f913…, 1.3-a05.48. Chưa LIVE.
- Tính năng mới: AI tự tìm và phân tích mã GitHub công khai.
  - Chat: "Tìm kho GitHub game rắn săn mồi" → 2 kho, kỹ thuật nhận diện được, liên kết đến đúng dòng, gợi ý áp dụng.
  - AI tự hành tự tra khi làm game, sửa game, làm dự án (cần quyền Internet và GitHub). Cùng kết quả thì không báo lại.
  - Không gửi lời nhắn, tệp hay token. Không chạy mã tải về. Mô hình chỉ nhận gợi ý viết sẵn trên máy.
- Claude sửa thêm: mô tả quyền GitHub; khi AI tự tra, cùng kết quả hoặc không đọc được tệp nào thì không báo.
- Để nguyên (hiếm gặp): "tự tìm hiểu về github …" đi vào tìm kho GitHub, không vào AI tự học.
- Gợi ý cho Tín thử A05.48:
  1. Cài đặt → Cập nhật ứng dụng → cài 1.3-a05.48.
  2. Cài đặt → Quyền của AI: bật Internet và GitHub.
  3. Nhắn "Tìm kho GitHub game rắn săn mồi". Chạm tên kho hoặc dòng kỹ thuật để mở GitHub.
  4. Bật AI tự hành, nhắn "Làm game rắn săn mồi". Xem gợi ý trong Chat rồi chơi thử. Thêm "không dùng mạng" thì AI không tra.
  5. Nếu app báo "GitHub đang giới hạn lượt tra cứu": khi không đăng nhập, GitHub cho khoảng 7 chủ đề mới mỗi giờ. Chờ rồi thử lại.
- Việc chờ Tín: cài A05.48; nhập tệp Gemma (đã kiểm SHA-256, đúng) vào ô trò chuyện và so với Qwen3.5-9B (mục A05.47 bên dưới).
- GPT sửa phần này: CommunityResearch.kt, `communityHint` trong MainActivity.kt. Chạy CommunityResearchTest, CommunityChatUiTest. Tra GitHub thật: `LIVE_GITHUB=1` (CommunityLiveTest).
- Chi tiết: PROGRESS.md mục A05.48.

## 20/12/2026 · GPT gửi tính năng tham khảo mã cộng đồng trên nền A05.47
- Đã hợp nhất vào A05.48 (b4ac69a). Ghi chú gốc của GPT bên dưới.

- Nhánh dev/gpt/community-research-20261220 tách từ ca7dbb7 để CI chạy cả bản thường và ARM64. Chờ duyệt, chưa phát hành, chưa thử trên RedMagic. Giữ nguyên số phiên bản để Claude chốt khi hợp nhất.
- Bật Internet và GitHub trong Quyền của AI. Thử nhắn “Tìm và phân tích kho GitHub game rắn săn mồi”. Chạm tên kho hoặc dòng kỹ thuật để đối chiếu. Thử tắt quyền GitHub rồi hỏi lại.
- Bật AI tự hành và nhắn “Làm game rắn săn mồi”. Kiểm tra gợi ý trong Chat, chơi thử, sửa game và thử lại với “không dùng mạng”. Tìm kiếm chỉ đọc, không chạy mã tải về. Xem mục ngày 20/12 ở cuối PROGRESS.md.

## A05.29 · Gói thử nghiệm ngày 17/12/2026

- TESTED trên máy phát triển, chưa LIVE trên RedMagic. Nhánh `dev/gpt/a05-29-on-device-20261217` tách từ A05.23 tại `6dba50b`. Xem [cách dùng và nghiệm thu A05.29](A05-29-NHIEM-VU.md).
- Chat → + → Nhiệm vụ. Tiếp tục theo mốc cục bộ, đối chiếu web, đề xuất sửa lỗi Actions, bộ nhớ theo dự án, điều chỉnh tải Qwen và hẹn giờ chỉ đọc. Chỉ gửi lên nhánh mới sau khi duyệt. Tác vụ đêm không có công cụ chạy mã.
- 152/152 bài uiTest trên JVM, 34/34 bài cổng kết nối đạt. APK debug và uiTest lite đã dựng trên máy phát triển. Cần duyệt kết quả CI ARM64, hợp nhất nếu đạt, ký bằng khóa A05 hiện tại rồi thử trên điện thoại.

## A05.47 (nhánh `claude/ui-chatgpt-20261216`)
- 20/12, Tín: "Hợp nhất phần gpt". Claude kiểm GitHub: không có PR đang mở; mọi nhánh `gpt/*` và `dev/gpt/*` đã nằm trong nhánh này (PR #4–#8 hợp nhất ngày 16–17/12); GitHub không có hoạt động mới sau 18/12. Chưa có gì mới để hợp nhất.
  - GPT gửi việc: tạo nhánh `gpt/<việc>-<ngày>` từ `claude/ui-chatgpt-20261216` mới nhất (A05.47, sau eb27d58), đẩy lên, mở PR vào `claude/ui-chatgpt-20261216`. Claude xem mã, hợp nhất, chạy kiểm thử, build và kiểm APK.
- A05.47 "AI trong app chạy được Gemma 4" (TESTED 248/248, GIT-VERIFIED CI run 32 2fff5eb sha dc271ef2…, chưa LIVE). Tín trả lời "Oke" khi được hỏi có làm hay không.
  - Nạp được GGUF gemma4 (E4B). Lời nhắc khớp mẫu chat chính thức trong llama.cpp, kiểm bằng jinja2. Native thêm BOS. Qwen không đổi.
  - Nhập tệp: đọc kiến trúc ở đầu tệp, từ chối ngay tệp không chạy được (mmproj, Llama…). Cài đặt ghi "Gemma 4 · … GiB".
  - Tải: kho ggml-org/gemma-4-E4B-it-GGUF, tệp Q4_K_M ~5,3 GB (tên tệp chưa tự kiểm vì máy phát triển không vào được huggingface.co).
  - Chưa chạy Gemma thật ở máy phát triển. Cần Tín thử trên điện thoại để so với Qwen3.5-9B.
  - GPT sửa phần này: EmbeddedModelGateway.kt (QwenArch, GemmaPrompt), GgufInfo.kt, cpp/qwen_jni.cpp. Chạy GemmaTest, EmbeddedModelGatewayTest.
  - CI run 31: job build lỗi một lần ở GameEditUiTest (test chập chờn, không tái hiện được). Đã làm test chắc hơn; run 32 qua hết.
  - Gợi ý cho Tín thử A05.47:
    1. ĐÃ TẢI (20/12, 22:44): `unsloth/gemma-4-E4B-it-GGUF/gemma-4-E4B-it-Q4_K_M.gguf`, 4,63 GiB, nằm ở Download. Tải tiếp sau một lần đứng; SHA-256 khớp Hugging Face ("Tệp đúng", 23:13). Bước tiếp: nhập vào app.
    2. Cài đặt → Qwen trong ứng dụng → Thay GGUF trò chuyện → chọn tệp. Muốn thử làm game bằng Gemma thì nhập vào ô lập trình; tệp Qwen gốc vẫn ở Download để nhập lại.
    3. Trò chuyện, làm game, so tốc độ và chất lượng với Qwen3.5-9B.
  - Chi tiết: PROGRESS.md mục A05.47.

## A05.46 (nhánh `claude/ui-chatgpt-20261216`)
- A05.46 "AI tự học" (TESTED 243/243, GIT-VERIFIED CI run 30 f31307c sha 690234fe…, chưa LIVE). Tín: "H nân cấp ai tự huấn luyện và tìm hiểu trên internet để huấn luyện".
  - Không huấn luyện lại Qwen trên điện thoại (cần GPU). AI ghi **bài học** vào **Sổ kinh nghiệm** rồi đọc lại khi làm việc.
  - Nguồn bài học: lỗi AI tự gặp khi chạy thử game; điều Tín phải nhắc (chê game, chê ảnh vừa vẽ); điều Tín dặn ("nhớ là…", "lần sau…"); tự học trên mạng ("AI tự học" theo 17 trang MDN về game; "tự học về <chủ đề>" đọc MDN hoặc Wikipedia, AI tự viết ghi chú).
  - Bài học hợp việc được chèn vào lời nhắc khi làm game mới, sửa game, vẽ hoặc chat. Xem và xóa ở Bộ nhớ → Sổ kinh nghiệm, hoặc chat "bạn đã học được gì".
  - Sổ chỉ lưu trong app; không ghi bí mật (mật khẩu/token/key). Tự học cần quyền Truy cập Internet.
  - Sửa kèm: "Nó vẽ cái gì vậy" không còn bị hiểu là lệnh vẽ.
  - Wikipedia chặn (HTTP 429) IP đám mây của máy phát triển; trên điện thoại Tín chưa kiểm chứng.
  - GPT sửa phần này: Lessons.kt, SelfStudy.kt. Chạy LessonsTest, SelfStudyTest, LearnChatUiTest.
  - Chi tiết: PROGRESS.md mục A05.46.
- Gợi ý cho Tín thử A05.46:
  1. Chat: "nhớ là game luôn có nút tạm dừng", rồi "làm game rắn săn mồi" (tin nhắn ghi "dùng 1 kinh nghiệm đã học").
  2. Cài đặt → Quyền của AI → bật Truy cập Internet. Chat: "AI tự học" (mỗi lần một bài), "tự học về Hà Nội".
  3. Chat: "bạn đã học được gì"; hoặc Bộ nhớ → Sổ kinh nghiệm để xem và xóa.
- Đề xuất nhận Gemma 4 E4B: đã làm ở A05.47.
- A05.45 (TESTED 229/229, GIT-VERIFIED CI run 29 01bcc9f sha 6cab2b71…, chưa LIVE). Tín 09:55 gửi ảnh Xưởng vẽ "con chó" ra khối đỏ + hình vàng, tên SPRITES.anh: "Nó vẽ cái gì vậy".
  - Qwen nhỏ đặt hình kém; tên "anh" vì "chó" bỏ dấu thành "cho" và bị lọc như từ đệm (đã sửa: lọc từ khi còn dấu).
  - Thêm **thư viện mẫu vẽ**: 61 mẫu (50 mới kiểu chibi + 11 ảnh mẫu cũ), 142 kiểu, đổi màu theo lời ("con mèo màu đen"). Vẽ ngay, không cần AI.
  - Vẽ lại đổi kiểu; nút **AI tự vẽ** để Qwen tự vẽ; yêu cầu thêm ("chó đội mũ") thì Qwen sửa mẫu, hỏng thì giữ mẫu; không có mẫu thì AI tự vẽ.
  - Chat dùng mẫu, nhắn lại thì dùng lại ảnh có sẵn; "AI tự vẽ …" thì AI vẽ.
  - Dùng mẫu là lựa chọn của Claude (khác tinh thần "AI phải tự biết" ở A05.39). App ghi rõ "từ mẫu" / "AI tự vẽ"; Tín muốn thì đảo lại được.
  - GPT thêm mẫu: sửa tools/mau-ve/gen_mau.py, chạy nó (sinh MauVeData.kt), chạy MauVeTest. Không sửa tay MauVeData.kt.
  - Chi tiết: PROGRESS.md mục A05.45.
- Tín hỏi mô hình tốt hơn (18/12): chưa có bản nào hơn rõ Qwen3.5-9B mà vừa máy. Chờ Tín quyết có làm bản nhận Gemma 4 E4B không (nay là A05.47). Chi tiết: PROGRESS.md cuối mục A05.45.
- Gợi ý cho Tín thử A05.45:
  1. Xưởng → AI vẽ "con chó" → Vẽ lại vài lần → bấm AI tự vẽ để so.
  2. Xưởng → AI vẽ "con mèo màu đen".
  3. Chat: "vẽ con chó đội mũ".
- A05.44 (TESTED 222/222, GIT-VERIFIED CI run 28 795374c sha 76d483fe…, chưa LIVE). Tín 09:26 gửi ảnh AI vẽ "mèo" ra hình tròn đỏ: "Này đâu phải con mèo", "thoát ra xưởng ai ko vẽ nữa sữa lại".
  - Qwen đã chép hình mẫu trong lời nhắc. Đã bỏ hình mẫu; AI phải ghi tên và vẽ đủ bộ phận (tai, mắt, ria, đuôi…).
  - Khi vẽ, Qwen chọn chữ có ngẫu nhiên (temperature 0,7) nên Vẽ lại ra ảnh khác. Việc khác vẫn chọn cố định.
  - Việc vẽ thuộc về app: rời Xưởng, rời app hay tắt màn hình vẫn vẽ tiếp (có dịch vụ nền). Quay lại thấy ảnh đã lưu, có nút Vẽ lại (thay ảnh) và Sửa.
  - Chi tiết: PROGRESS.md mục A05.44.
- Gợi ý cho Tín thử A05.44:
  1. Xưởng → AI vẽ "con mèo cam" → Vẽ, rồi sang tab Chat.
  2. Đợi vài phút, quay lại Xưởng.
  3. Chưa giống mèo thì bấm Vẽ lại.
- A05.43 (TESTED 221/221, GIT-VERIFIED CI run 27 4effc5e sha 9f8755b6…, chưa LIVE). Tín gửi ảnh Xưởng → AI vẽ "vẽ con mèo cam" báo "Mô hình chưa sẵn sàng." và nhắn "Nân lên 100x100".
  - Lỗi báo sai: AI đã trả lời, nhưng app luôn kèm lỗi mặc định. Giờ chỉ báo lỗi khi AI không trả lời; không ra ảnh thì hiện "AI viết: «…»".
  - Ảnh 100×100: AI vẽ bằng SVG, app tự đổi thành điểm ảnh (SvgArt.kt), bảng 32 màu, ảnh hiện dần khi AI viết.
  - 12 ảnh mẫu vẽ lại 100×100, cùng tên cũ. Ảnh mẫu cũ chưa sửa được thay; ảnh đã sửa hay đã xóa giữ nguyên.
  - Trình vẽ: cỡ 16/32/64/100; hai ngón phóng to và kéo; công cụ Kéo; nét 1/3/6.
  - Chi tiết: PROGRESS.md mục A05.43.
- Gợi ý cho Tín thử A05.43:
  1. Xưởng → AI vẽ "con mèo cam" (100×100).
  2. Chat: "vẽ con mèo cam".
  3. Xưởng → Vẽ mới → 100×100, thử hai ngón phóng to.
- A05.42 (TESTED 208/208, GIT-VERIFIED CI run 25 2f7bd38 sha ac0419dd…, chưa LIVE). Tín: "Dùng tính năng vẽ bị bung them 100 tính năng / Ai làm việc bị giới hạn 10 phút khubg chat tự động sử dụng xưởng".
  - Chat tự dùng Xưởng: tin có "vẽ …" được xử lý trước mọi nhánh khác, không còn sang AI dự án.
    - "vẽ con mèo cam": AI vẽ trong chat, lưu vào Xưởng (SPRITES.meo_cam), có nút Sửa trong Xưởng.
    - "vẽ … cho game …": vẽ rồi sửa game đó để dùng ảnh.
    - "làm đồ họa cho game": sửa game hiện có bằng ảnh trong Xưởng.
    - "dùng tính năng vẽ" / "mở xưởng": mở tab Xưởng.
  - Bỏ mốc 10 phút. AI tự hành chỉ tự dừng khi 20 phút không có tiến triển, hoặc sau 3 giờ. Qwen C++ chỉ dừng khi 180 giây không ra chữ.
  - Game mới được gợi ý ảnh hợp ("Nên dùng: SPRITES.tao" cho rắn săn mồi).
  - Chi tiết: PROGRESS.md mục A05.42.
  - Cách hiểu câu "bị bung thêm 100 tính năng" là suy đoán. Đã hỏi Tín ảnh chụp nếu đó là lỗi khác.
- Gợi ý cho Tín thử A05.42:
  1. Chat: "vẽ con mèo cam".
  2. Chat (đang có game rắn săn mồi): "vẽ quả táo cho game rắn săn mồi".
  3. Chat: "dùng tính năng vẽ".
- A05.41: Tín đi ngủ và giao Claude tự quyết ("Đề xuất làm luôn để tôi đi ngủ còn bạn làm").
- A05.41 "Xưởng đồ họa" (TESTED 197/197, GIT-VERIFIED CI run 24 86c5117 sha cb9f9f15…, chưa LIVE). Tín: "làm studio như Godot để làm đồ họa cho game".
  - Tab mới **Xưởng** ở thanh dưới, gồm Đồ họa và Game.
  - Đồ họa:
    - vẽ ảnh pixel 16×16 hoặc 32×32, có Bút, Tẩy, Đổ màu, Hút màu, Lật, Hoàn tác và khung hình hoạt hình;
    - 12 ảnh mẫu;
    - **AI vẽ**: Qwen trả lưới ký tự màu, app dựng thành ảnh.
  - Game dùng ảnh bằng SPRITES.<tên>. App chèn ảnh khi chơi hoặc chạy thử; tệp game lưu vẫn gọn.
  - Lời nhắc tạo game có danh sách ảnh. Game gọi ảnh không có thì app báo lỗi để AI sửa.
  - Chi tiết: PROGRESS.md mục A05.41.
- Gợi ý cho Tín thử:
  1. Xưởng → AI vẽ "con mèo cam".
  2. Chat: "làm game bắn thiên thạch". AI nên dùng SPRITES.tau và SPRITES.thien_thach.
  3. Khi đang sửa game cũ, nhắn "dùng hình ảnh trong xưởng cho đẹp hơn".
- A05.40 (TESTED 187/187, GIT-VERIFIED CI run 23 8dd68af sha f078961e…, chưa LIVE):
  - Khi AI đang chạy vẫn mở được chat khác hoặc chat mới. Tin gửi ở đó xếp hàng và chạy lần lượt trong đúng chat của nó. Có chip "Đang chạy" để quay lại.
  - Mã dài hơn 10 dòng được gói lại; bấm "Xem mã" mới mở toàn màn hình.
  - "game khác/mới" không lặp game cũ.
  - Sửa game theo số dòng (EDIT a-b) thay vì viết lại cả tệp.
  - Hướng dẫn giao diện đẹp hơn. Chạy thử báo nền trắng trơn, canvas nhỏ, nút mặc định.
  - Chi tiết: PROGRESS.md mục A05.40.
- Kiểm thử UI Compose trong Robolectric: thư viện dùng UnconfinedTestDispatcher, nên mã app sau withContext(IO) chạy trên luồng IO. Đây có thể là nguyên nhân lỗi NPE "scope is null" chập chờn (CI run 19 và một lần chạy cục bộ). Nếu CI vấp lỗi này: chạy lại; đừng sửa mã app vì lỗi này.
- A05.39 (TESTED 181/181, GIT-VERIFIED CI run 22 45b75f5 sha 625cfb04…, chưa LIVE). Tín quyết định 00:2x: "AI phải tự biết mà viết", tức app KHÔNG tự gắn nút vào game.
  - AI tự viết 4 nút <button> ◀ ▲ ▼ ▶ theo luật trong lời nhắc.
  - Bước chạy thử đo như người kiểm thử: nút có hiện trong khung màn hình thật không, có gắn sự kiện chạm không. Sai thì gửi lỗi cụ thể để AI tự sửa (≤2 lần).
  - Chip "Sửa game" đã tắt mà nhắn về game vừa làm ("ko có nút duy chuyển") thì vẫn vào Xưởng game.
- A05.38 (TESTED 179/179, GIT-VERIFIED CI run 21 33eb37a sha d33ce486…, LIVE 00:22: chip Sửa game hiện, Xưởng game sửa được nhưng nút vẫn không hiện): sửa game sau khi chơi thử. Mở lại chat vừa làm game (vd. sau cập nhật app) hoặc bấm Chơi thử → nhãn "Sửa game" bật lại, tin tiếp theo sửa đúng game đó. Game chỉ có phím mũi tên mà thiếu nút ◀ ▲ ▼ ▶ trên màn hình bị coi là lỗi, AI tự sửa. "gửi lại code (mới)" → hiện mã HTML của game, không chạy dự án Termux. A05.37 LIVE 23:57: game ran-san-moi hiện được (Tín chơi và báo "thiếu nút di chuyển").
- Câu hỏi mở với Tín: làm "Sổ kinh nghiệm" (AI ghi bài học/quy tắc, chạy trên máy, miễn phí) chưa có quyết định. Huấn luyện thật chỉ làm được trên GPU miễn phí (Kaggle/Colab) với Qwen3.5 4B/2B; 9B cần ~22 GB VRAM.
- A05.37 (TESTED 176/176, GIT-VERIFIED CI run 20 8d759f9 sha 39d282b0…, LIVE 23:57: trang game tải được): sửa khung Chơi thử trắng (hộp cát chặn nhầm trang game data:); A05.36 LIVE 23:37: "chạy thử" → Xưởng game tạo ran-san-moi bản web, màn hình Chơi thử mở.
- A05.36 (TESTED 174/174, GIT-VERIFIED CI run 18 0aaa823 sha 2b488077…, chưa LIVE): "chạy thử" tìm game trong 16 tin gần nhất (A05.35 chỉ xét tin có mã mới nhất nên lỡ khi có khối bash ai-on chen giữa); dự án: PLAN rồi trả lời chữ → nhắc một lần làm bước thật.
- A05.35 (TESTED 172/172, GIT-VERIFIED CI run 17 8110319 sha ec8123ac…, chưa LIVE): "chạy thử/chơi thử" mở game đang sửa hoặc khối HTML gần nhất; mã pygame gần nhất → Xưởng game làm lại bản web. A05.34 đã LIVE-VERIFIED 23:17: mã có màu, công cụ tự bật (nhãn AI tự chọn 4 công cụ).
- A05.34 (TESTED 171/171, GIT-VERIFIED CI run 16 e785203 sha ab8f557a…, chưa LIVE): công cụ tự bật khi mở app (hỏi một lần nếu thiếu quyền; Hủy/Tắt thì nhớ); mã trong chat có màu (không tím); khối HTML có nút Chơi thử; mọi yêu cầu "làm/tạo game …" (không Python…) vào Xưởng game.
- A05.33 (TESTED 166/166, GIT-VERIFIED CI run 15 a2b9e1b sha a3c5061c…, chưa LIVE): các công cụ bật cùng lúc được (Tín yêu cầu). Menu + → "Bật tất cả công cụ"; ToolRouter chọn Terminal / dự án / tự hành / web theo từng tin nhắn; nhãn "AI tự chọn: … ✕". Tự hành vẫn chỉ Offline; lệnh và ghi tệp vẫn hỏi theo Quyền của AI. Python mã thoát 5 (không có test) = "CHƯA CÓ KIỂM THỬ", không còn FAIL.
- A05.32 (TESTED 161/161, GIT-VERIFIED CI run 14 4cbce99 sha 2f50f55c…, chưa LIVE): nút **Xóa** cho từng ô mô hình (có xác nhận); một ô trống thì mô hình còn lại dùng cho mọi việc; xóa hết thì về Termux. Tín muốn dùng một Qwen: khuyên Qwen3.5-9B ở ô Lập trình, xóa ô Trò chuyện.
- A05.31 (TESTED 159/159, GIT-VERIFIED CI run 13 1a6c972 sha 9d38a147…, chưa LIVE): app nhận thêm mô hình **Qwen3.5** (kiến trúc qwen35, trả lời không suy luận dài); hạn sinh chữ 3–10 phút theo độ dài. Khuyên Tín: Trò chuyện = Qwen3.5-4B Q4_K_M, Lập trình = Qwen3.5-9B Q4_K_M. Gemma 4 chưa hỗ trợ (khác mẫu lời nhắc).
- Tín quyết định bỏ 2 Qwen cũ (Qwen3 1.7B, Qwen 7B). Nhập Qwen3.5 sẽ ghi đè ô cũ. Lệnh Termux mới: `ai-on --update --allow-run` (không A05_MODEL), xóa .gguf khỏi Download để Termux không nạp mô hình thứ hai.
- A05.30 (TESTED 158/158, GIT-VERIFIED CI run 12 6130742 sha a35be522…, chưa LIVE): **Xưởng game** — "làm một game" → Qwen trong app viết 1 tệp HTML5, app chạy thử ngầm trong WebView (không mạng), gửi lỗi thật cho AI sửa ≤2 lần, lưu trong app; nút **Chơi thử**; nhãn "Sửa game" để sửa tiếp. Không cần Termux. Native cho phép 2048 token. Chặn AI lặp PLAN/lặp bước (dừng sau 3 lần). Mã: GameStudio.kt, ui/GameView.kt, MainActivity.buildGame.

## A05.29 — đã hợp nhất PR #8 của GPT
- Claude duyệt + hợp nhất 17/12 (TESTED 152/152; GIT-VERIFIED: CI 82581fd lần chạy 11, APK ký đúng, v1.3-a05.29; chưa LIVE). Chat → + → Nhiệm vụ: tiếp tục dự án, hẹn giờ một lần (chỉ đọc/lập kế hoạch), kiểm tra GitHub Actions + AI đề xuất sửa theo chú thích lỗi, tự quản RAM/pin/nhiệt cho Qwen, đối chiếu Wikipedia + Wikidata, "Đọc web" liên kết tài liệu. Claude sửa thêm: tệp AI vừa tạo trong lượt không bị hỏi lại như ghi đè. Chi tiết: PROGRESS.md mục "Claude duyệt + hợp nhất A05.29".

## A05.23 — đã hợp nhất PR #7 của GPT
- Claude duyệt + hợp nhất 17/12 (TESTED 135/135; GIT-VERIFIED: CI bba4f82 lần chạy 10, APK ký đúng, v1.3-a05.23; chưa LIVE). CI cần Robolectric tải android-all qua bản sao Google (đã cấu hình trong app/build.gradle.kts). Claude sửa thêm: AutoTaskService luôn startForeground trước khi tự dừng (tránh app bị Android đóng khi lượt kết thúc quá nhanh); User-Agent tra cứu không chứa tên tài khoản/kho. Chi tiết: PROGRESS.md mục "Claude duyệt + hợp nhất A05.23".

## A05.23 — nhánh thử nghiệm GPT ngày 17/12/2026 (ghi chú gốc của GPT)

- TESTED trên môi trường phát triển, chưa LIVE trên điện thoại. Từ A05.22 tại `a36c765`, nhánh `dev/gpt/a05-23-local-autonomy-20261217`. Xem [cách dùng và nghiệm thu](A05-23-TU-HANH.md).
- Chat → + → AI tự hành. Qwen cục bộ, tra cứu có nguồn, tự chờ mạng, kiểm thử và sửa trong dự án Termux. Chỉ dùng API công khai để tra cứu. Chế độ GitHub giữ bước duyệt trước khi gửi.
- Đã đóng gói debug và uiTest lite. 134/134 bài uiTest trên JVM và 34/34 bài của cổng đạt. Quy trình sửa và kiểm thử dùng phản hồi mô hình theo kịch bản và chạy Python thật. Cần kiểm tra CI ARM64, hợp nhất sau khi duyệt, xác minh bản ký A05 và thử trên RedMagic. Không cài đè bằng APK thử.

## Mốc trước khi làm A05.23 — A05.22 (nhánh `claude/ui-chatgpt-20261216`)
- A05.22 (GIT-VERIFIED: CI ba29d70 lần chạy 8, APK ký đúng, v1.3-a05.22; chưa LIVE): "làm một game"/"tạo app…"/"tự tạo dự án đi" trong Chat → AI tự tạo dự án trong Termux `~` (PLAN → NEW → CREATE main.py/test_main.py/README → TEST python), không cần vào Kho mã; nút "Ghi tất cả" trong hộp thoại ghi tệp; xong tự mở dự án ở Kho mã → Bộ nhớ máy. Mã: ChatIntent.newProjectTask/newProjectRequest, MainActivity.startNewProject.
- A05.21 (GIT-VERIFIED; LIVE 18:17: cập nhật trong app A05.19 → A05.21 đạt): chỉ chuyển "Nhánh theo dõi" sang nhánh ai vừa gửi khi đó là kho của app và có tệp ngoài docs/ + *.md (giống paths-ignore CI); nhánh chưa có bản build → chấm vàng + nút Về nhánh chính. Máy Tín đang theo dõi `ai/sua-1712-1727` (chỉ README, không build) → cần bấm Về nhánh chính.
- A05.20 (GIT-VERIFIED: CI dbf365d lần chạy 6, APK ký đúng, v1.3-a05.20; chưa LIVE): Chat + "AI đọc & sửa dự án" khi Kho mã đang mở kho GitHub → AI đọc nhánh, sửa giữ trong app, cuối lượt hiện "Thay đổi chờ gửi" + Gửi lên GitHub / Bỏ → 1 commit trên nhánh `ai/chat-…` MỚI (kiểm tra blob sha, giữ mode tệp, cấm .github/). Mã: GitHubAgent.kt, GitHubClient.commitChanges.
- A05.19 (LIVE-VERIFIED 17/12: Sửa tay README → Gửi → nhánh ai/sua-1712-1727, commit 874ad7e đúng 1 dòng; CHƯA LIVE: Sửa bằng AI + build nhánh ai + cập nhật theo nhánh ai): Kho mã → GitHub sửa tệp (AI hoặc tay) → Gửi lên nhánh `ai/…` (tạo từ nhánh đang xem) → GitHub Actions build + ký → app theo dõi nhánh đó và báo bản mới. Chỉ ghi `ai/…`, cấm `.github/`, dừng nếu tệp trên nhánh đích đã khác. Nhánh ai/… cần Claude xem lại rồi mới gộp vào nhánh chính.
- CI build APK ký khóa A05 ĐẠT (17/12, commit 407a879, GIT-VERIFIED): mỗi lần đẩy mã (không phải chỉ docs) lên nhánh này hoặc `ai/**`, GitHub tự build + ký và cập nhật bản phát hành `apk-<nhánh>`.
- A05.18 (LIVE-VERIFIED 17/12: bản CI cài đè giữ dữ liệu; nút Tải bản mới + Cài đặt đưa máy Tín lên A05.19 thành công): Cài đặt → "Cập nhật ứng dụng": app đọc bản phát hành công khai `apk-<nhánh>` (không gửi token), so commit, tải APK vào cache, kiểm tra kích thước + SHA-256 + chứng chỉ ký = bản đang cài, rồi mở trình cài của Android (quyền REQUEST_INSTALL_PACKAGES + FileProvider chỉ ở build `uiTest`). BuildConfig: GIT_COMMIT, GIT_TIME, UPDATE_TAG. CI ký bằng signingConfig `a05` khi có biến A05_KEYSTORE; lỗi CI được ghi thành annotation đọc được qua API check-runs. CI tải thư viện qua bản sao Maven Central của Google (`.github/ci/maven-central-mirror.gradle`) vì Maven Central hay báo 429 cho máy GitHub.
- APK: build type `uiTest`, package `com.example.aioffline.a05ui`, nhãn "AI Ngoại Tuyến A05", v1.3-a05. Cài song song A01–A03 Live, dữ liệu riêng.
- Giao diện kiểu ChatGPT đơn sắc (sáng/tối/hệ thống, không tím), thanh bên lịch sử, Markdown/bảng/khối mã + Sao chép, hiện từng chữ, Cài đặt, trang Quyền truy cập (quyền mặc định tắt, ghi "Chưa khả dụng"; chỉ "Dùng API tính phí" có tác dụng).
- Logic AI giữ nguyên A03 (bộ nhớ quy tắc → Qwen qua cổng → GPT tùy chọn). Không sửa gateway, Bridge, main, nhánh A01–A04.
- Kiểm thử: JVM 35/35 PASS, ảnh render `docs/screenshots/`. Chi tiết: `docs/PROGRESS.md` mục A05, A05.1.

## LIVE-VERIFIED trên điện thoại Tín (16/12)
- Cổng AI 127.0.0.1:18787 + Qwen3 1.7B (`/storage/emulated/0/Download/qwen3-1.7b-q4_k_m.gguf`) xanh; Termux Agent/Bridge 127.0.0.1:8765 `/health` HTTP 200 xanh.
- Lệnh chạy cổng (phiên Termux riêng, giữ mở):
  `python ~/a03_gateway.py --llama-server /data/data/com.termux/files/usr/bin/llama-server --model /storage/emulated/0/Download/qwen3-1.7b-q4_k_m.gguf --threads 6`
  rồi dán mã ghép nối vào A05 → Cài đặt → Kết nối → Lưu & kiểm tra.
- Bài học: nếu báo `A03_GATEWAY_NOT_READY` → đã có cổng cũ chạy (`pgrep -af a03_gateway`); dùng mã cũ hoặc dừng cổng cũ rồi chạy lại. Mã ghép nối đúng dài 43 ký tự — không dán nhầm token Agent.
- Chưa nghiệm thu: chất lượng trả lời Qwen, trang Quyền truy cập trên máy thật.

## A05.2 (mới): tự kết nối
- Cài lệnh 1 lần: `curl -fsSL -o $PREFIX/bin/ai-on https://raw.githubusercontent.com/tranxuantin123/AI-Offline-Android/claude/ui-chatgpt-20261216/scripts/a05/ai-on && chmod +x $PREFIX/bin/ai-on && ai-on --update`
- Sau đó chỉ cần `ai-on` (hoặc `ai-on --gpt`), mở app → tự ghép nối. Chi tiết PROGRESS A05.2. LIVE-VERIFIED: tự ghép nối PASS (21:22). Chưa xác nhận GPT trả lời.

## A05.3 (mới): tra cứu web
- Nút quả địa cầu trong khung chat → Wikipedia → Qwen/GPT trả lời kèm nguồn. TESTED, chưa LIVE. Tiếp theo theo thứ tự Tín duyệt: GitHub → chạy lệnh Termux → Google Drive.

## A05.5 (mới): GitHub trong Kho mã (chỉ đọc)
- Kho mã → Cho phép GitHub → mở kho "chủ/kho" hoặc chọn từ danh sách (khi có token) → duyệt, đọc tệp → "Hỏi AI về tệp này" gửi ≤1500 ký tự đầu tệp vào chat. Token tùy chọn, lưu mã hóa Keystore. TESTED (45/45 + live đọc kho công khai). LIVE 21:42: token + danh sách 8 kho OK; chưa xác nhận đọc tệp/Hỏi AI. Mã: `GitHubClient.kt`, `ui/CodeRepoScreen.kt`. Tiếp theo: chạy lệnh Termux → Google Drive → ghi/sửa mã qua GitHub.

## A05.6 (mới): Terminal giống Termux
- Thanh bên → Terminal; cổng phải chạy `ai-on --update --allow-run` (lần đầu, để tải cổng mới), sau đó `ai-on --allow-run`. /run tắt mặc định, mọi lệnh do Tín bấm chạy; nút "Chạy" ở khối bash của AI chỉ điền lệnh. "Hỏi AI" gửi kết quả lệnh vào chat. TESTED (49/49 + 21/21 + đầu-cuối với cổng thật). LIVE 21:52–21:55: đã cài a05.6, cổng + Qwen + Bridge xanh; app chạy `ls -la` qua cổng OK (A05_RUN); 22:00 màn Terminal hiển thị kết quả đầy đủ, đèn xanh → LIVE-VERIFIED. Tín chọn không đổi/ẩn mã ghép nối dù ảnh chụp có lộ mã. Mã: `Terminal.kt`, `ui/TerminalScreen.kt`, `GatewayClient.run`, gateway `run_shell`. Tiếp theo: Google Drive.

## A05.7 (mới): AI dùng Terminal + thanh dưới
- Chat → + → "AI dùng Terminal": AI tự đề xuất/chạy lệnh (hỏi trước mặc định, tối đa 5 lệnh), đọc kết quả, trả lời. Terminal: dừng lệnh, giữ export, 1–30 phút, cuộn ngang, menu lệnh, giải thích lệnh offline, dịch kết quả (nhanh/AI). Thanh dưới Chat/Terminal/Kho mã/Bộ nhớ/Cài đặt; màn Bộ nhớ. Cổng cần `ai-on --update --allow-run`. TESTED (55/55 + 25/25 + đầu-cuối), chưa LIVE. Mã: `TerminalAgent` (Terminal.kt), `CommandHelp.kt`, `OutputTranslator.kt`, `ui/TerminalScreen.kt`, `ui/BottomBar.kt`, `ui/MemoryScreen.kt`, `runAgent` (MainActivity). Tiếp theo: Google Drive (chờ Tín chọn rclone hay đăng nhập trong app); dòng "Chạy lệnh: Bật/Tắt" trong Cài đặt → Kết nối.

## A05.8 (mới): đọc dự án + sửa mã trên máy
- Kho mã → Trên máy: duyệt ~ và bộ nhớ máy, xem tệp, Hỏi AI (tệp/thư mục), Sửa tay, Sửa bằng AI (chọn dòng → AI viết lại → xem khác biệt → ghi). Cổng /fs/list|read|write (trong ~ và /storage/emulated/0, sao lưu ~/.a03/backups, chống ghi đè khi tệp đổi). TESTED (61/61 + 28/28 + đầu-cuối), chưa LIVE. Mã: `LocalFiles.kt`, `CodeEdit.kt`, `ui/LocalFilesView.kt`, gateway `LocalFiles`. Tiếp theo: commit/push GitHub từ app; Google Drive (chờ Tín chọn).

## A05.9 (mới): tệp lớn + báo cổng cũ
- GitHub/Trên máy mở tệp tới 1 MB, chia trang, tìm trong tệp; "Hỏi AI" chọn đoạn khớp câu hỏi (`FileContext.kt`). Cổng trả `no_such_path`; 404 khác = cổng cũ → app hiện lệnh `ai-on --update --allow-run`. TESTED, chưa LIVE.
- Tín chọn Google Drive = Cách 1 (rclone qua Termux). Việc tiếp theo của Claude.
- Cổng: hết kẹt "Cổng 18788 đang được dùng" (bỏ qua TIME_WAIT, tự dừng model sót của A03, đóng Termux cũng tắt model); `ai-on --update` tự cập nhật chính nó. TESTED.

## A05.10 (mới): AI tự đọc & sửa dự án
- Chat → "+" → "AI tự đọc & sửa dự án": LIST/READ/FIND/EDIT/CREATE trong thư mục đang mở ở Kho mã → Trên máy; tối đa 10 bước, 3 lần ghi; mỗi lần ghi xem khác biệt rồi "Ghi/Bỏ qua" (Quyền → "AI tự sửa tệp dự án"), sao lưu ~/.a03/backups. Cổng thêm /fs/search. Mã: `ProjectAgent.kt`. TESTED (có chạy thật với cổng), chưa LIVE.
- APK A05.10 tải tại Release: https://github.com/tranxuantin123/AI-Offline-Android/releases/tag/a05.10 (Tín tự tạo; phiên Claude không được tạo Release). Bản sau: Claude gửi APK + nội dung, Tín tạo Release.
- Lưu ý phối hợp: phiên Claude khác cần đọc nhánh `claude/ui-chatgpt-20261216` (không phải main) và không push vào nhánh này.

## A05.11 (mới): tên "A XT AI" (GPT) + build bằng khóa cũ
- Mã GPT (PR #3, #4) + khóa ký cũ (chứng chỉ a420f913…3b1a) → cài đè được. TESTED. Khóa ký chỉ có ở máy Claude + bản Tín cất riêng; GPT/CI chưa được build APK để cài đè.

## A05.12 (mới): PR #5 GPT đã hợp nhất
- AI tạo dự án (PLAN/NEW/MKDIR), chạy kiểm thử cố định (TEST python/node), lưu tiến độ theo cuộc trò chuyện ("Tiếp tục"). Claude sửa TEST python → `python -B`. TESTED, ký khóa cũ. Quy trình: GPT làm nhánh gpt/* + PR vào nhánh này; Claude review, kiểm thử, build, ký.

## A05.13 (mới): hiểu "sữa mã" = "sửa mã"
- `ChatIntent.kt`: lệnh lập trình ngắn (gõ sai/không dấu) → app tự hướng dẫn + nút "Bật AI đọc & sửa dự án"/"Mở Kho mã", không hỏi Qwen; câu dài được sửa chính tả trong ngữ cảnh mã trước khi gửi. Cổng: lời dặn biết đây là app lập trình. TESTED (83/83, cổng 34/34), ký khóa cũ. Chưa LIVE.

## A05.14 (mới): AI tự đọc dự án
- `ProjectScan.kt`: app tự nhận diện loại dự án/tệp chính/kiểm thử, báo trong chat và đưa vào lời nhắc. "sữa"/"sửa mã" khi bật AI đọc & sửa → AI tự tìm hiểu rồi sửa (không hỏi lại). Đính kèm thư mục/tệp Bộ nhớ máy đi vào AI dự án. A05.13 "sữa mã" đã LIVE-VERIFIED. A05.14 TESTED (87/87), chưa LIVE.

## A05.15 (mới): PR #6 GPT — Qwen chạy trực tiếp trong app
- llama.cpp (ghim d2462f8) qua JNI, CPU arm64; nhập GGUF trong Cài đặt → "Qwen trong ứng dụng"; ô trò chuyện + ô lập trình. Build cần NDK 28.2.13676358, CMake 3.22.1, `scripts/a06/prepare-llama.sh`, cờ `-Pa05Native=true` (không cờ → bản A05.14 không native). Claude sửa: hết giờ trả phần đã viết; lời dặn "sữa mã". TESTED 92/92, ký khóa cũ. LIVE-VERIFIED 17/12: nhập Qwen3 1.7B + chat "AI trong ứng dụng" trên RedMagic.

## A05.16 (mới): từng chữ + Dừng, thời gian, giọng nói
- Qwen trong app hiện từng chữ (JNI listener) + nút Dừng cho mọi nguồn; "Đang xử lý · x giây" và "• x giây" dưới câu trả lời; Bộ nhớ vào menu ≡; nhớ chế độ/web/Terminal/dự án/cuộc chat sau khi thoát; mic nhập giọng nói + loa đọc to. Ảnh: chờ Tín chọn cách. TESTED 96/96, ký khóa cũ. Chưa LIVE.

## A05.17 (mới): đọc chữ trong ảnh
- ML Kit Text Recognition (trong APK, ngoại tuyến, tiếng Việt) qua "+" → "Ảnh: đọc chữ trong ảnh"; đã gỡ backend gửi thống kê của ML Kit. APK 27,9 MB. TESTED 98/98. Chưa LIVE.
- Kế tiếp đã chọn: AI tự build APK qua GitHub Actions (chờ Tín đồng ý lưu khóa ký vào GitHub Secrets).

## Rủi ro / việc chờ Tín
- GitHub Actions đã chạy lại được (17/12). Secret `A05_KEYSTORE_B64` đã có (Tín thêm 17/12) → workflow `a05-apk.yml` build APK ký khóa A05 và đăng lên bản phát hành thử nghiệm `apk-<nhánh>`. Xem kết quả qua API `commits/<sha>/check-runs` (đường dẫn Actions bị proxy chặn).
- APK ký bằng debug key của phiên cloud hiện tại; phiên mới → khóa khác → không cài đè A05. Đề xuất lưu khóa ký cố định vào Google Drive của Tín (chưa duyệt).
- Gemini: Tín đã hủy; không có trên GitHub.
- Không gửi nội dung `agent.token`, `github.token` vào chat.

## Việc tiếp theo (Tín chọn)
1. AI tra cứu web (Wikipedia, không key/phí) → ghép ngữ cảnh ≤ ~1500 ký tự gửi Qwen (cổng: mỗi tin ≤ 2000 ký tự, tổng ≤ 10000, LOCAL_MAX_TOKENS 256).
2. Kho mã + GitHub. 3. Khóa ký cố định. Sau đó: Drive làm kho kiến thức, trí nhớ dài hạn.

## Build (cloud)
- Môi trường "ai-offline-android" cho phép dl.google.com. SDK: `sdkmanager "platforms;android-34" "build-tools;34.0.0"`, `local.properties` sdk.dir.
- `gradle --no-daemon :app:testUiTestUnitTest :app:assembleUiTest`; ảnh: `-Pscreenshots --tests '*ScreenshotTest*'`.
