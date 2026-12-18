package com.relieflink.security;

import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.relieflink.models.User;
import com.relieflink.repos.UserRepo;

@Service
public class CustomUserDetailsService implements UserDetailsService {

	@Autowired
	private UserRepo userRepo;

	@Override
	public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + normalizedEmail));

		return org.springframework.security.core.userdetails.User.builder()
			.username(user.getEmail())
			.password(user.getPasswordHash())
			.disabled(!user.isActive())
			.authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())))
			.build();
	}
}
