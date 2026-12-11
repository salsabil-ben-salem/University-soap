package tn.univ.scolarite.service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import tn.univ.scolarite.exception.ApiException;
import tn.univ.scolarite.model.Utilisateur;
import tn.univ.scolarite.repository.UtilisateurRepository;
import tn.univ.scolarite.soap.dto.SessionDto;

/** Connexion par email + mot de passe (BCrypt). Les sessions sont gardées en mémoire (8 h). */
@Service
@RequiredArgsConstructor
public class AuthService {
    private static final long TTL_MS = 8L * 3600 * 1000;
    private record Session(Long userId, long expires) {}

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final UtilisateurRepository users;
    private final PasswordEncoder encoder;

    public SessionDto login(String email, String motDePasse) {
        if (email == null || email.isBlank() || motDePasse == null || motDePasse.isEmpty())
            throw new ApiException(400, "L'email et le mot de passe sont obligatoires.");
        Utilisateur u = users.findByEmailIgnoreCase(email.trim())
            .filter(x -> encoder.matches(motDePasse, x.getMotDePasse()))
            .orElseThrow(() -> new ApiException(401, "Email ou mot de passe incorrect."));
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(u.getId(), System.currentTimeMillis() + TTL_MS));
        return new SessionDto(token, u.getRole(), u.getNom(), u.getEmail(), u.getIdEtudiant());
    }

    /** Retourne l'utilisateur lié au jeton, ou null si le jeton est absent, inconnu ou expiré. */
    public Utilisateur find(String token) {
        if (token == null || token.isBlank()) return null;
        Session s = sessions.get(token.trim());
        if (s == null) return null;
        if (s.expires() < System.currentTimeMillis()) { sessions.remove(token.trim()); return null; }
        return users.findById(s.userId()).orElse(null);
    }

    public void logout(String token) { if (token != null) sessions.remove(token.trim()); }
}
