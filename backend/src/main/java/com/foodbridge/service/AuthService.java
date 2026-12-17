package com.foodbridge.service;

import com.foodbridge.enums.*;

import com.foodbridge.dto.AuthDtos.*;
import com.foodbridge.entity.*;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.*;
import com.foodbridge.security.CustomUserDetailsService;
import com.foodbridge.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final DonorRepository donorRepository;
    private final NgoRepository ngoRepository;
    private final VolunteerRepository volunteerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final NotificationService notificationService;
    private final CustomUserDetailsService userDetailsService;

    public AuthService(
            UserRepository userRepository,
            DonorRepository donorRepository,
            NgoRepository ngoRepository,
            VolunteerRepository volunteerRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            NotificationService notificationService,
            CustomUserDetailsService userDetailsService
    ) {
        this.userRepository = userRepository;
        this.donorRepository = donorRepository;
        this.ngoRepository = ngoRepository;
        this.volunteerRepository = volunteerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.notificationService = notificationService;
        this.userDetailsService = userDetailsService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() == Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Admin accounts cannot be self-registered");
        }
        if (userRepository.existsByEmailIgnoreCase(req.email().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(req.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(req.role());
        user.setPhone(req.phone());
        user.setAddress(req.address());
        user.setCity(req.city() != null && !req.city().isBlank() ? req.city().trim() : "Bengaluru");
        user.setActive(true);
        User savedUser = userRepository.save(user);
        userDetailsService.evict(savedUser.getEmail());

        String orgLabel = req.organizationName() != null && !req.organizationName().isBlank()
                ? req.organizationName().trim() : savedUser.getFullName();

        Donor donor = null;
        NGO ngo = null;
        Volunteer volunteer = null;

        if (req.role() == Role.DONOR) {
            donor = new Donor();
            donor.setUser(savedUser);
            donor.setOrganizationName(orgLabel);
            donor.setDonorType(req.organizationType() != null && !req.organizationType().isBlank() ? req.organizationType().trim() : "Restaurant");
            donor.setFssaiNumber(req.registrationNumber());
            donor.setBio(req.verificationDetails());
            donor.setVerificationStatus(VerificationStatus.VERIFIED);
            donor = donorRepository.save(donor);
        } else if (req.role() == Role.NGO) {
            ngo = new NGO();
            ngo.setUser(savedUser);
            ngo.setOrganizationName(orgLabel);
            ngo.setOrganizationType(req.organizationType() != null && !req.organizationType().isBlank() ? req.organizationType().trim() : "NGO / Shelter");
            ngo.setRegistrationNumber(req.registrationNumber());
            ngo.setVerificationDetails(req.verificationDetails());
            ngo.setPreferredCategories(req.preferredCategories() != null && !req.preferredCategories().isBlank()
                    ? req.preferredCategories().trim() : "COOKED_MEALS,BAKERY,PRODUCE");
            ngo.setDailyCapacityServings(req.dailyCapacityServings() != null ? req.dailyCapacityServings() : 100);
            ngo.setAcceptingDonations(true);
            ngo.setVerificationStatus(VerificationStatus.PENDING);
            ngo = ngoRepository.save(ngo);
        } else if (req.role() == Role.VOLUNTEER) {
            volunteer = new Volunteer();
            volunteer.setUser(savedUser);
            volunteer.setVehicleType(req.vehicleType() != null && !req.vehicleType().isBlank() ? req.vehicleType().trim() : "Two-Wheeler / Bike");
            volunteer.setLicenseNumber(req.registrationNumber());
            volunteer.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
            volunteer.setVerificationStatus(VerificationStatus.VERIFIED);
            volunteer = volunteerRepository.save(volunteer);
        }

        notificationService.notifyUser(
                savedUser,
                "Welcome to FoodBridge!",
                savedUser.getRole() == Role.NGO
                        ? "Your NGO account is registered and submitted for admin verification."
                        : "Your " + savedUser.getRole().name() + " account is ready.",
                "SUCCESS"
        );
        notificationService.logActivity(savedUser, "USER_REGISTERED",
                orgLabel + " registered as " + savedUser.getRole().name() + " in " + savedUser.getCity());

        String token = jwtService.generateToken(savedUser);
        return new AuthResponse(token, UserSummary.from(savedUser, donor, ngo, volunteer));
    }

    public AuthResponse login(LoginRequest req) {
        User user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account has been suspended. Please contact an administrator.");
        }
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, toUserSummary(user));
    }

    @Transactional
    public UserSummary updateProfile(User user, UpdateProfileRequest req) {
        if (req.fullName() != null && !req.fullName().isBlank()) user.setFullName(req.fullName().trim());
        if (req.phone() != null) user.setPhone(req.phone().trim());
        if (req.address() != null) user.setAddress(req.address().trim());
        if (req.city() != null && !req.city().isBlank()) user.setCity(req.city().trim());
        User savedUser = userRepository.save(user);
        userDetailsService.evict(savedUser.getEmail());

        if (savedUser.getRole() == Role.DONOR) {
            Donor donor = donorRepository.findByUserId(savedUser.getId()).orElseGet(() -> {
                Donor d = new Donor();
                d.setUser(savedUser);
                d.setOrganizationName(savedUser.getFullName());
                return d;
            });
            if (req.organizationName() != null && !req.organizationName().isBlank()) donor.setOrganizationName(req.organizationName().trim());
            if (req.organizationType() != null && !req.organizationType().isBlank()) donor.setDonorType(req.organizationType().trim());
            if (req.registrationNumber() != null) donor.setFssaiNumber(req.registrationNumber().trim());
            if (req.verificationDetails() != null) donor.setBio(req.verificationDetails().trim());
            donorRepository.save(donor);
        } else if (savedUser.getRole() == Role.NGO) {
            NGO ngo = ngoRepository.findByUserId(savedUser.getId()).orElseGet(() -> {
                NGO n = new NGO();
                n.setUser(savedUser);
                n.setOrganizationName(savedUser.getFullName());
                return n;
            });
            if (req.organizationName() != null && !req.organizationName().isBlank()) ngo.setOrganizationName(req.organizationName().trim());
            if (req.organizationType() != null && !req.organizationType().isBlank()) ngo.setOrganizationType(req.organizationType().trim());
            if (req.registrationNumber() != null) ngo.setRegistrationNumber(req.registrationNumber().trim());
            if (req.verificationDetails() != null) {
                ngo.setVerificationDetails(req.verificationDetails().trim());
                if (ngo.getVerificationStatus() == VerificationStatus.REJECTED) {
                    ngo.setVerificationStatus(VerificationStatus.PENDING);
                }
            }
            if (req.preferredCategories() != null) ngo.setPreferredCategories(req.preferredCategories().trim());
            if (req.dailyCapacityServings() != null && req.dailyCapacityServings() > 0) ngo.setDailyCapacityServings(req.dailyCapacityServings());
            if (req.acceptingDonations() != null) ngo.setAcceptingDonations(req.acceptingDonations());
            ngoRepository.save(ngo);
        } else if (savedUser.getRole() == Role.VOLUNTEER) {
            Volunteer vol = volunteerRepository.findByUserId(savedUser.getId()).orElseGet(() -> {
                Volunteer v = new Volunteer();
                v.setUser(savedUser);
                return v;
            });
            if (req.availabilityStatus() != null) vol.setAvailabilityStatus(req.availabilityStatus());
            if (req.vehicleType() != null) vol.setVehicleType(req.vehicleType().trim());
            if (req.registrationNumber() != null) vol.setLicenseNumber(req.registrationNumber().trim());
            volunteerRepository.save(vol);
        }

        notificationService.logActivity(savedUser, "PROFILE_UPDATED", "Updated profile for " + savedUser.getEmail());
        return toUserSummary(savedUser);
    }

    public UserSummary toUserSummary(User user) {
        Donor donor = user.getRole() == Role.DONOR ? donorRepository.findByUserId(user.getId()).orElse(null) : null;
        NGO ngo = user.getRole() == Role.NGO ? ngoRepository.findByUserId(user.getId()).orElse(null) : null;
        Volunteer vol = user.getRole() == Role.VOLUNTEER ? volunteerRepository.findByUserId(user.getId()).orElse(null) : null;
        return UserSummary.from(user, donor, ngo, vol);
    }

    public User getByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }

    public Donor getDonorForUser(User user) {
        return donorRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Donor profile not found for this user"));
    }

    public NGO getNgoForUser(User user) {
        return ngoRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "NGO profile not found for this user"));
    }

    public Volunteer getVolunteerForUser(User user) {
        return volunteerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Volunteer profile not found for this user"));
    }
}

