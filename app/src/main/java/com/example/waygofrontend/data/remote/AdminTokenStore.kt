package com.example.waygofrontend.data.remote

/** Giữ token admin trong bộ nhớ (mất khi đóng app, không lưu xuống đĩa). */
object AdminTokenStore {
    @Volatile
    var token: String? = null

    fun clear() {
        token = null
    }
}
