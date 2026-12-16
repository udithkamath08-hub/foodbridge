package com.foodbridge.entity;

import com.foodbridge.enums.*;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "food_donations")
public class FoodDonation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "donor_id", nullable = false)
    private Donor donor;

    @NotBlank
    @Column(nullable = false, length = 160)
    private String title;

    @NotBlank
    @Column(nullable = false, length = 1500)
    private String description;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FoodCategory category;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DietaryType dietaryType;

    @Column(length = 500)
    private String ingredients;

    @Column(length = 255)
    private String allergens;

    @Min(1)
    @Column(nullable = false)
    private Integer totalServings;

    @Min(0)
    @Column(nullable = false)
    private Integer remainingServings;

    @DecimalMin("0.2")
    @Column(nullable = false)
    private Double estimatedWeightKg;

    @Column(length = 80)
    private String quantityLabel;

    @NotBlank
    @Column(nullable = false, length = 255)
    private String pickupAddress;

    @NotBlank
    @Column(nullable = false, length = 80)
    private String city;

    private Double latitude;
    private Double longitude;

    @Column(length = 120)
    private String pickupWindow;

    @Column(length = 255)
    private String storageNotes;

    @Column(length = 500)
    private String imageUrl;

    @Column(nullable = false)
    private LocalDateTime preparedAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean expiryAlertSent = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ListingStatus status = ListingStatus.AVAILABLE;

    @JsonIgnore
    @OneToMany(mappedBy = "donation", fetch = FetchType.LAZY)
    private List<DonationRequest> requests = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.preparedAt == null) this.preparedAt = now.minusHours(1);
        if (this.remainingServings == null) this.remainingServings = this.totalServings;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    public Donor getDonor() { return donor; }
    public void setDonor(Donor donor) { this.donor = donor; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public FoodCategory getCategory() { return category; }
    public void setCategory(FoodCategory category) { this.category = category; }

    public DietaryType getDietaryType() { return dietaryType; }
    public void setDietaryType(DietaryType dietaryType) { this.dietaryType = dietaryType; }

    public String getIngredients() { return ingredients; }
    public void setIngredients(String ingredients) { this.ingredients = ingredients; }

    public String getAllergens() { return allergens; }
    public void setAllergens(String allergens) { this.allergens = allergens; }

    public Integer getTotalServings() { return totalServings; }
    public void setTotalServings(Integer totalServings) { this.totalServings = totalServings; }

    public Integer getRemainingServings() { return remainingServings; }
    public void setRemainingServings(Integer remainingServings) { this.remainingServings = remainingServings; }

    public Double getEstimatedWeightKg() { return estimatedWeightKg; }
    public void setEstimatedWeightKg(Double estimatedWeightKg) { this.estimatedWeightKg = estimatedWeightKg; }

    public String getQuantityLabel() { return quantityLabel; }
    public void setQuantityLabel(String quantityLabel) { this.quantityLabel = quantityLabel; }

    public String getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public String getPickupWindow() { return pickupWindow; }
    public void setPickupWindow(String pickupWindow) { this.pickupWindow = pickupWindow; }

    public String getStorageNotes() { return storageNotes; }
    public void setStorageNotes(String storageNotes) { this.storageNotes = storageNotes; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public LocalDateTime getPreparedAt() { return preparedAt; }
    public void setPreparedAt(LocalDateTime preparedAt) { this.preparedAt = preparedAt; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public boolean isExpiryAlertSent() { return expiryAlertSent; }
    public void setExpiryAlertSent(boolean expiryAlertSent) { this.expiryAlertSent = expiryAlertSent; }

    public ListingStatus getStatus() { return status; }
    public void setStatus(ListingStatus status) { this.status = status; }

    public List<DonationRequest> getRequests() { return requests; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

