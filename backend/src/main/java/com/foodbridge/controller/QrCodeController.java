package com.foodbridge.controller;

import com.foodbridge.entity.DonationRequest;
import com.foodbridge.entity.FoodDonation;
import com.foodbridge.entity.User;
import com.foodbridge.enums.Role;
import com.foodbridge.exception.ApiException;
import com.foodbridge.security.JwtService;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.FoodListingService;
import com.foodbridge.service.FoodRequestService;
import com.foodbridge.service.QrCodeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/qr")
public class QrCodeController {

    private final QrCodeService qrCodeService;
    private final FoodListingService listingService;
    private final FoodRequestService requestService;
    private final JwtService jwtService;
    private final AuthService authService;

    public QrCodeController(
            QrCodeService qrCodeService,
            FoodListingService listingService,
            FoodRequestService requestService,
            JwtService jwtService,
            AuthService authService
    ) {
        this.qrCodeService = qrCodeService;
        this.listingService = listingService;
        this.requestService = requestService;
        this.jwtService = jwtService;
        this.authService = authService;
    }

    /** Public: contains only non-sensitive listing information. */
    @GetMapping(value = "/listing/{id}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> listingQr(@PathVariable Long id) {
        FoodDonation f = listingService.getEntityById(id);
        String payload = String.format(
                "FOODBRIDGE|DONATION#%d|%s|%d/%d_SERVINGS|DEADLINE:%s",
                f.getId(), f.getTitle(), f.getRemainingServings(), f.getTotalServings(), f.getExpiresAt()
        );
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                .body(qrCodeService.generatePng(payload, 240, 240));
    }

    /**
     * Authenticated + ownership-restricted. The handover QR carries an HMAC verification
     * signature, so it is only ever issued to the donor, the receiving NGO, or an admin -
     * never to the courier, who must obtain it from the donor/NGO at the physical handover.
     */
    @GetMapping(value = "/request/{id}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> requestHandoverQr(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        DonationRequest r = requestService.getEntityById(id);

        boolean allowed = actor.getRole() == Role.ADMIN
                || r.getNgo().getUser().getId().equals(actor.getId())
                || r.getDonation().getDonor().getUser().getId().equals(actor.getId());
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not authorized to view this handover QR code");
        }

        String sig = jwtService.signQrPayload("REQ:" + r.getId() + ":" + r.getHandoverCode());
        String payload = String.format(
                "FOODBRIDGE|HANDOVER|REQ#%d|SERVINGS:%d|SIG:%s",
                r.getId(), r.getRequestedServings(), sig
        );
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                .header("Cache-Control", "no-store")
                .body(qrCodeService.generatePng(payload, 240, 240));
    }
}
