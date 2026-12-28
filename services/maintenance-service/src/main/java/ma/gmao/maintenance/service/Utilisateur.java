package ma.gmao.maintenance.service;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/** Auteur d'une demande : identifiant Keycloak et rôles du jeton. */
public record Utilisateur(String id, Set<String> roles) {

    /** Rôles qui agissent sur tous les OT, même si le compte est aussi technicien. */
    private static final Set<String> TOUS_LES_OT = Set.of("ROLE_RESP_MAINTENANCE", "ROLE_MAGASINIER", "ROLE_ADMIN");

    public static Utilisateur de(Authentication authentification) {
        Collection<? extends GrantedAuthority> droits = authentification.getAuthorities();
        return new Utilisateur(authentification.getName(),
                droits.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet()));
    }

    /** Un technicien ne voit et ne modifie que les OT qui lui sont affectés. */
    public boolean estLimiteASesOt() {
        return roles.stream().noneMatch(TOUS_LES_OT::contains);
    }
}
