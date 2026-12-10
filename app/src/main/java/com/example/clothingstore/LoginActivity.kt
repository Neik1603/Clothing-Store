package com.example.clothingstore

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.SessionManager
import com.example.clothingstore.data.User
import com.example.clothingstore.data.UserDao
import com.example.clothingstore.databinding.ActivityLoginBinding
import com.example.clothingstore.ui.KeyboardScrollHelper
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var session: SessionManager
    private var registerMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (session.isLoggedIn()) { goMain(); return }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        KeyboardScrollHelper.attach(binding.root, binding.root)

        val dao = AppDatabase.getInstance(this).userDao()

        binding.toggleMode.check(R.id.btnTabLogin)
        binding.toggleMode.addOnButtonCheckedListener { _, id, checked ->
            if (checked) setMode(id == R.id.btnTabRegister)
        }
        setMode(false)

        binding.btnSubmit.setOnClickListener {
            if (registerMode) register(dao) else login(dao)
        }
    }

    /** Chuyển giữa chế độ Đăng nhập và Đăng ký. */
    private fun setMode(register: Boolean) {
        registerMode = register
        val vis = if (register) View.VISIBLE else View.GONE
        binding.tilDisplayName.visibility = vis
        binding.tilConfirm.visibility = vis
        binding.btnSubmit.text = if (register) "Đăng ký tài khoản" else "Đăng nhập"
        clearErrors()
    }

    private fun clearErrors() {
        binding.tilUsername.error = null
        binding.tilPassword.error = null
        binding.tilConfirm.error = null
    }

    private fun login(dao: UserDao) {
        clearErrors()
        val u = binding.etUsername.text.toString().trim()
        val p = binding.etPassword.text.toString()
        if (u.isEmpty() || p.isEmpty()) {
            toast("Vui lòng nhập tên đăng nhập và mật khẩu"); return
        }
        lifecycleScope.launch {
            val user = dao.findByUsername(u)
            if (user != null && SessionManager.verify(u, p, user.passwordHash)) {
                // Tài khoản cũ dùng cách băm yếu: nâng cấp lên PBKDF2 ngay lần đăng nhập này
                if (SessionManager.isLegacy(user.passwordHash)) {
                    dao.updatePassword(user.id, SessionManager.newHash(p))
                }
                session.login(user.id, user.username, user.displayName)
                goMain()
            } else {
                binding.tilPassword.error = "Sai tên đăng nhập hoặc mật khẩu"
            }
        }
    }

    private fun register(dao: UserDao) {
        clearErrors()
        val u = binding.etUsername.text.toString().trim()
        val name = binding.etDisplayName.text.toString().trim().ifEmpty { u }
        val p = binding.etPassword.text.toString()
        val c = binding.etConfirm.text.toString()

        if (u.length < 3) { binding.tilUsername.error = "Tên đăng nhập từ 3 ký tự"; return }
        if (p.length < 6) { binding.tilPassword.error = "Mật khẩu từ 6 ký tự"; return }
        if (p != c) { binding.tilConfirm.error = "Mật khẩu xác nhận không khớp"; return }

        lifecycleScope.launch {
            if (dao.findByUsername(u) != null) {
                binding.tilUsername.error = "Tên đăng nhập đã tồn tại"
            } else {
                val id = dao.insert(
                    User(username = u, passwordHash = SessionManager.newHash(p), displayName = name)
                )
                session.login(id, u, name)
                goMain()
            }
        }
    }

    private fun goMain() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
