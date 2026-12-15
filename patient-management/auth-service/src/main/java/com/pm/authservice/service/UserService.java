package com.pm.authservice.service;

import com.pm.authservice.repository.UserRepository;
import com.pm.authservice.model.User;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    private final UserRepository repository;
    public UserService(UserRepository repository) { this.repository = repository; }
    public Optional<User> findByEmail(String email) { return repository.findByEmail(email); }
}
