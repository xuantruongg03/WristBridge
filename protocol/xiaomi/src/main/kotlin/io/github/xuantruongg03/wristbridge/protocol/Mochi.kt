package io.github.xuantruongg03.wristbridge.protocol

/** Xiaomi WearPacket WATCH_FACE (4). Never overwrite, remove or activate a different dial. */
internal enum class Mochi(val id: String, val revision: String, private val hash: String) {
    ORIGINAL("562081726", "1.0", "4294e6fc1d5676e7624583729c0a9e80a0892fff70238f6b0853128336bfa830"),
    CUB("562081726", "1.1", "20ce4c75907a829460e7d9940d0b04576c96df0714e297ab654bda7dd2023ca3"),
    LIVELY("562081727", "1.2", "767b49473930561d078285bc325b4590979712868135cd908bb9349991db1b27"),
    GESTURES("562081728", "1.3", "3d8782dfef69a6857ba8e933ac85033516b5e840e2459050bb4e9b292de1ff1a"),
    CUB_COAT_FIRST("562081729", "1.4", "2182c9af7a9ed173442f705edf60e3149d6bfa71512f0cbd47f8eddeb6744a35"),
    CUB_COAT("562081729", "1.4", "b42ed1f9a6b546d54e8d185caf1c80b42baf716d6ec260eae9ef25be7f2159e7"),
    TAPS("562081730", "1.5", "4eb6323441fd950b5067a9e8eb5701a4b06ba15169263772d69d52f61899954a"),
    GROVE("562081731", "1.6", "1ebe873ed97643fb83cdfd6ba1f59246cfcca0d167673e4c5c75965acc74ffa4"),
    CANOPY("562081732", "1.7", "efccb40dbb70b131f6b78b436658a6760cb93e952d85119af6a5a29f4496ed9c"),
    PORTRAIT("562081733", "1.8", "c5f72bc47d44f5c172812b56bc493c0a158726fe85125159abb78e36b844b5d2"),
    CHASE("562081734", "1.9", "2757ead43f6d989a84028f17c3b788397e934547f612716649b82ed8760e94de"),
    BOUND("562081735", "1.10", "04bc2b9453bb3b14f3301153ad97f8b49e849dbfe57d02e3f45edf0041396896"),
    DAILY("562081736", "2.0", "0a8afc9c431e9d544abc8b45423de803a90601acc3b7db1f8de714c824bce76e"),
    SMOOTH("562081737", "2.1", "be4d7b760b8ce226ddd518842ba6f51e05003bef77a40ebffd119afefaaf6ec9"),
    CALENDAR("562081738", "2.2", "8662695f7062ef6450ab5573654f13bfc99b0a019131a591925d980c6350ba6e"),
    SOFT("562081739", "2.3", "640f7da5bca307f199138c46226bce3d023371ccfa8c4541498d33baea90fcc2"),
    LIDS("562081740", "2.4", "3adb7d1ac1b14f84d4dede4d696492f49e64e5663fbad5dfebea8c170f28cf91"),
    BREATH("562081741", "2.5", "5b7d31c1fe3c07491bfcab04b668f82cf71350808968758c84a23ac03952ccff");

    companion object {
        fun verified(sha256: String, size: Int? = null): Mochi {
            entries.singleOrNull { it.hash == sha256 }?.let { return it }
            val bytes = size?.let { "$it byte · " }.orEmpty()
            throw WatchFailure("Tệp chưa khớp bản Mochi đã kiểm tra trên điện thoại. " +
                "${bytes}SHA-256 ${sha256.take(12)}… · Chưa gửi sang đồng hồ. " +
                "Mở tab Mặt số để cài trực tiếp bản có sẵn.")
        }
    }

    fun request(size: Int) = command(4, 4) {
        nested(6) {
            text(1, id)
            number(2, size.toLong())
            number(3, 65536)
        }
    }

    fun inList(body: Fields): Boolean {
        val items = body.nested(1).list(1)
        verify(items.size in 1..512, "Không xác nhận được danh sách mặt đồng hồ.")
        val ids = items.map { it.text(1) }
        verify(ids.all { it.isNotBlank() } && ids.distinct().size == ids.size,
            "Đồng hồ trả về danh sách mặt không hợp lệ.")
        return id in ids
    }

    fun prepare(body: Fields): Int? {
        verify(body.has(9) xor body.has(5), "Chưa có xác nhận sẵn sàng cài mặt đồng hồ.")
        if (body.has(5)) {
            ready(body.int(5))
            return null
        }
        val reply = body.nested(9)
        verify(reply.text(1) == id, "Đồng hồ trả lời cho mặt đồng hồ khác.")
        ready(reply.int(2))
        verify((reply.optional(3) ?: 0) == 0, "Đồng hồ yêu cầu nén chưa hỗ trợ.")
        return reply.optional(4)
    }

    fun confirm(result: Fields) {
        verify(result.text(1) == id, "Kết quả không khớp với mặt Mochi.")
        when (val code = result.int(2)) {
            2, 3 -> return
            0 -> throw WatchFailure("Đồng hồ không xác minh được tệp mặt đồng hồ.")
            else -> throw WatchFailure("Đồng hồ từ chối cài mặt đồng hồ · mã $code.")
        }
    }
}
