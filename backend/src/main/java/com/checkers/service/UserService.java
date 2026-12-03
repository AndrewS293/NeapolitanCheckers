package com.checkers.service;

import com.checkers.datatrans.RegisterRequest;
import com.checkers.model.User;
import com.checkers.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
// implements user service for the application
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }
    // register a new user with the provided registration request
    // throws IllegalArgumentException if any validation fails
    // returns the saved user entity if registration is successful
    public User register(RegisterRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Registration details are required");
        }

        String username = request.getUsername() == null
                ? "" : request.getUsername().trim();
        String password = request.getPassword();
        String email = request.getEmail() == null
                ? "" : request.getEmail().trim();

        // validate the username
        if (username.isBlank()) {
        throw new IllegalArgumentException("Username is required");
        }

        if (username.length() < 3) {
            throw new IllegalArgumentException("Username must be at least 3 characters");
        }

        if (!username.matches("^[a-zA-Z0-9_]+$")) {
            throw new IllegalArgumentException("Username can only contain letters, numbers, and underscores");
        }

        if (username.length() > 25) {
            throw new IllegalArgumentException("Username cannot exceed 25 characters");
        }


        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username already exists");
        }

        if (email.isBlank()) {

        throw new IllegalArgumentException("Email is required");

        }

        if (!email.contains("@")) {
        
        throw new IllegalArgumentException("Invalid email address");
        }   

        if (password == null || password.isBlank()) {
        throw new IllegalArgumentException("Password is required");
       

        }

        if (password.length() > 50) {
            throw new IllegalArgumentException("Password cannot exceed 50 characters");
        }

        if (containsWhitespace(password)) {
            throw new IllegalArgumentException("Password cannot contain spaces");
        }

        if (password.matches(".*[<>\"'%;)(&+].*")) {
            throw new IllegalArgumentException("Password cannot contain special characters like <, >, \", ', %, ;, ), (, &, +");
        }
        
        if (password.matches(".*[A-Z].*") &&
            password.matches(".*[a-z].*") &&
            password.matches(".*\\d.*")) {
        } else {
            throw new IllegalArgumentException("Password must contain at least one uppercase letter, one lowercase letter, and one number");
        }

        if (password.length() < 8) {

        throw new IllegalArgumentException("Password must be at least 8 characters");

        }

        //if no errors creates a new user and saves it to the database
        User user = new User();

        user.setUsername(username);
        user.setEmail(email);

        user.setPasswordHash(
                passwordEncoder.encode(password)
        );

        return userRepository.save(user);
    }

    // authenticate a user with the provided username and password
    // throws IllegalArgumentException if the username or password is invalid
    // returns the user entity if authentication is successful


    public User login(String username, String password) {
        String normalizedUsername = username == null ? "" : username.trim();
        if (normalizedUsername.isEmpty()
                || containsWhitespace(normalizedUsername)
                || password == null || containsWhitespace(password)) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        //checks if the username exists and if the password matches the hashed password in the database
        User user = userRepository.findByUsername(normalizedUsername)
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid username or password"));

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        return user;
    }

    private static boolean containsWhitespace(String value) {
        return value.codePoints().anyMatch(codePoint ->
                Character.isWhitespace(codePoint)
                        || Character.isSpaceChar(codePoint));
    }

    // find a user by their ID
    // throws IllegalArgumentException if the user is not found
    // returns the user entity if found
    public User findById(Long id) {

        return userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));
    }
}