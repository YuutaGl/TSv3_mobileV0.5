package com.tsv3.mobile.ui.main

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.data.config.ThemeStore
import com.tsv3.mobile.data.network.ApiException
import com.tsv3.mobile.databinding.FragmentProfileBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private var avatarData = ""

    private val pickImage = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val uri = result.data?.data ?: return@registerForActivityResult
        val b = _binding ?: return@registerForActivityResult
        val app = activity?.application as? App ?: return@registerForActivityResult
        val data = encodeImage(uri) ?: return@registerForActivityResult
        avatarData = data
        app.themeStore.avatar = data
        decodeImage(data)?.let { b.avatar.setImageBitmap(it) }
        val vm = viewLifecycleOwner
        vm.lifecycleScope.launch { post("avatar", mapOf("avatar" to data), "Аватара обновлена") }
    }

    override fun onCreateView(inflater: LayoutInflater, c: ViewGroup?, s: Bundle?) =
        FragmentProfileBinding.inflate(inflater, c, false).root.also { _binding = FragmentProfileBinding.bind(it) }

    override fun onViewCreated(view: View, state: Bundle?) {
        val app = requireActivity().application as App
        viewLifecycleOwner.lifecycleScope.launch {
            val p = try {
                app.tickets.profile()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _binding?.status?.text = e.message ?: getString(R.string.error_generic)
                return@launch
            }
            val b = _binding ?: return@launch
            b.username.text = "@${p.username}"
            b.displayName.setText(p.displayName)
            if (p.avatar.isNotBlank()) {
                avatarData = p.avatar
                decodeImage(p.avatar)?.let { b.avatar.setImageBitmap(it) }
            } else if (app.themeStore.avatar.isNotBlank()) {
                avatarData = app.themeStore.avatar
                decodeImage(avatarData)?.let { b.avatar.setImageBitmap(it) }
            }
        }
        binding.pickAvatar.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            pickImage.launch(Intent.createChooser(intent, getString(R.string.change_avatar)))
        }
        binding.saveName.setOnClickListener {
            val b = _binding ?: return@setOnClickListener
            val name = b.displayName.text.toString().trim()
            if (name.isEmpty()) { b.status.text = "Имя не может быть пустым"; return@setOnClickListener }
            viewLifecycleOwner.lifecycleScope.launch { post("name", mapOf("display_name" to name), "Имя обновлено") }
        }
        binding.savePassword.setOnClickListener {
            val b = _binding ?: return@setOnClickListener
            val cur = b.currentPassword.text.toString()
            val new = b.newPassword.text.toString()
            val confirm = b.confirmPassword.text.toString()
            if (new.length < 8) { b.status.text = "Новый пароль — минимум 8 символов"; return@setOnClickListener }
            if (new != confirm) { b.status.text = "Пароли не совпадают"; return@setOnClickListener }
            val vm = viewLifecycleOwner
            vm.lifecycleScope.launch {
                if (post("password", mapOf("current_password" to cur, "new_password" to new,
                        "confirm_password" to confirm), "Пароль изменён")) {
                    _binding?.let { curB ->
                        curB.currentPassword.text?.clear()
                        curB.newPassword.text?.clear()
                        curB.confirmPassword.text?.clear()
                    }
                }
            }
        }
        val themes = mapOf(R.id.themeDark to ThemeStore.THEME_DARK,
            R.id.themeLight to ThemeStore.THEME_LIGHT, R.id.themeMidnight to ThemeStore.THEME_MIDNIGHT)
        (themes.entries.firstOrNull { it.value == app.themeStore.theme }?.key)?.let {
            binding.themeGroup.check(it)
        }
        binding.themeGroup.setOnCheckedChangeListener { _, id ->
            val act = activity ?: return@setOnCheckedChangeListener
            val t = themes[id] ?: return@setOnCheckedChangeListener
            app.themeStore.theme = t
            app.applyTheme()
            act.recreate()
        }
    }

    /** Возвращает true, если запрос успешен (нужно для очистки полей пароля). */
    private suspend fun post(action: String, payload: Map<String, String>, success: String): Boolean {
        val app = activity?.application as? App ?: return false
        val ctx = context
        return try {
            app.tickets.updateProfile(action, payload)
            _binding?.status?.text = success
            if (ctx != null) Toast.makeText(ctx, success, Toast.LENGTH_SHORT).show()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = (e as? ApiException)?.message ?: e.message ?: getString(R.string.error_generic)
            _binding?.status?.text = msg
            if (ctx != null) Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            false
        }
    }

    private fun encodeImage(uri: Uri): String? {
        val ctx = context ?: return null
        val raw = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
        val scaled = Bitmap.createScaledBitmap(bitmap, 256, 256, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun decodeImage(data: String): Bitmap? = runCatching {
        val raw = Base64.decode(data.substringAfter(","), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(raw, 0, raw.size)
    }.getOrNull()

    override fun onDestroyView() { _binding = null; super.onDestroyView() }
}
