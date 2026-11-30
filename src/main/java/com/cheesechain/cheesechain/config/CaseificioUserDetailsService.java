package com.cheesechain.cheesechain.config;

import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Carica i dettagli del caseificio per l'integrazione con Spring Security.
 */
@Service
@RequiredArgsConstructor
public class CaseificioUserDetailsService implements UserDetailsService {

    private final CaseificioRepository caseificioRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        if (email == null || email.isBlank()) {
            throw new UsernameNotFoundException("Email non valida");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Caseificio caseificio = caseificioRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("Caseificio non trovato: " + normalizedEmail));

        return User.withUsername(caseificio.getEmail())
                .password(caseificio.getPasswordHash())
                .roles("CASEIFICIO")
                .build();
    }
}
