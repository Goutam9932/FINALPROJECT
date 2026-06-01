package com.portal.config;

import com.portal.entity.Role;
import com.portal.entity.User;
import com.portal.repository.RoleRepository;
import com.portal.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.*;

@Component
public class CustomOAuth2SuccessHandler implements AuthenticationSuccessHandler {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();

        System.out.println("==================================");
        System.out.println("WSO2 USER ATTRIBUTES");
        System.out.println("==================================");

        oAuth2User.getAttributes().forEach((k, v) ->
                System.out.println(k + " = " + v));

        System.out.println("==================================");

        // Email
        String email = oAuth2User.getAttribute("email");

        if (email == null) {
            email = oAuth2User.getAttribute("preferred_username");
        }

        if (email == null) {
            email = oAuth2User.getName() + "@sso.company.com";
        }

        // Name
        String fullName = oAuth2User.getAttribute("name");

        if (fullName == null || fullName.isEmpty()) {
            fullName = oAuth2User.getAttribute("given_name");
        }

        if (fullName == null || fullName.isEmpty()) {
            fullName = "SSO User";
        }

        String username = email.split("@")[0];

        // ============================
        // Extract Roles From WSO2
        // ============================

        List<String> ssoRoles = new ArrayList<>();

        Object rolesObj = oAuth2User.getAttribute("roles");

        if (rolesObj == null) {
            rolesObj = oAuth2User.getAttribute("http://wso2.org/claims/role");
        }

        if (rolesObj == null) {
            rolesObj = oAuth2User.getAttribute("groups");
        }

        if (rolesObj instanceof Collection<?>) {

            for (Object role : (Collection<?>) rolesObj) {

                if (role != null) {
                    ssoRoles.add(role.toString());
                }
            }
        }
        else if (rolesObj instanceof String) {

            String roleString = (String) rolesObj;

            ssoRoles.addAll(Arrays.asList(roleString.split(",")));
        }

        System.out.println("SSO Roles : " + ssoRoles);

        boolean isAdmin = ssoRoles.stream()
                .anyMatch(role ->
                        role.toUpperCase().contains("ADMIN"));

        System.out.println("Is Admin : " + isAdmin);

        String localRole = isAdmin
                ? "ROLE_ADMIN"
                : "ROLE_USER";

        // ============================
        // Save / Update User
        // ============================

        User user = userRepository
                .findByUsername(username)
                .orElse(null);

        if (user == null) {

            user = new User(
                    username,
                    UUID.randomUUID().toString(),
                    email,
                    "SSO Department",
                    fullName
            );
        }

        user.setEmail(email);
        user.setFullName(fullName);

        Role role = roleRepository
                .findByName(localRole)
                .orElse(null);

        Set<Role> roles = new HashSet<>();

        if (role != null) {
            roles.add(role);
        }

        user.setRoles(roles);

        userRepository.save(user);

        // ============================
        // Redirect
        // ============================

        if (isAdmin) {

            System.out.println("Redirecting To Admin Dashboard");

            response.sendRedirect("/admin-dashboard");

        } else {

            System.out.println("Redirecting To User Dashboard");

            response.sendRedirect("/user-dashboard");
        }
    }
}