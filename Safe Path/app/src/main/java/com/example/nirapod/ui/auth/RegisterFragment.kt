package com.example.nirapod.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.nirapod.NirapodApplication
import com.example.nirapod.R
import com.example.nirapod.core.AppConfig
import com.example.nirapod.core.UiResult
import com.example.nirapod.data.model.UserRole
import com.example.nirapod.databinding.FragmentRegisterBinding
import com.example.nirapod.ui.common.NirapodViewModelFactory
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {
    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels {
        NirapodViewModelFactory(requireActivity().application as NirapodApplication)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val roles = if (AppConfig.firebaseConfigured) {
            listOf(UserRole.CITIZEN.name)
        } else {
            listOf(UserRole.CITIZEN.name, UserRole.AUTHORITY.name)
        }
        binding.roleDropdown.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, roles))
        binding.roleDropdown.setText(UserRole.CITIZEN.name, false)
        binding.btnRegister.setOnClickListener {
            viewModel.register(
                name = binding.etName.text?.toString().orEmpty(),
                email = binding.etEmail.text?.toString().orEmpty(),
                password = binding.etPassword.text?.toString().orEmpty(),
                role = binding.roleDropdown.text.toString().ifBlank { UserRole.CITIZEN.name }
            )
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    binding.progress.isVisible = state is UiResult.Loading
                    binding.btnRegister.isEnabled = state !is UiResult.Loading
                    when (state) {
                        is UiResult.Success -> {
                            if (findNavController().currentDestination?.id == R.id.registerFragment) {
                                findNavController().navigate(R.id.action_register_to_home)
                            }
                            viewModel.clearState()
                        }
                        is UiResult.Error -> {
                            Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG).show()
                            viewModel.clearState()
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
