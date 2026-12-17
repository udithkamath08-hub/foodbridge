package com.foodbridge.service;

import com.foodbridge.dto.AuthDtos.UserSummary;
import com.foodbridge.dto.DeliveryDtos.DeliveryResponse;
import com.foodbridge.dto.FoodListingDtos.ListingResponse;
import com.foodbridge.entity.Donor;
import com.foodbridge.entity.FoodDonation;
import com.foodbridge.entity.User;
import com.foodbridge.enums.FoodCategory;
import com.foodbridge.enums.Role;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.DonorRepository;
import com.foodbridge.repository.FoodDonationRepository;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates downloadable Sustainability Impact Certificates (OpenPDF) and
 * formula-safe RFC-4180 CSV reports for Administrators.
 */
@Service
public class ReportExportService {

    private final DonorRepository donorRepository;
    private final FoodDonationRepository donationRepository;
    private final FoodScienceDatasetService datasetService;
    private final AnalyticsService analyticsService;
    private final FoodListingService listingService;
    private final DeliveryService deliveryService;

    public ReportExportService(
            DonorRepository donorRepository,
            FoodDonationRepository donationRepository,
            FoodScienceDatasetService datasetService,
            AnalyticsService analyticsService,
            FoodListingService listingService,
            DeliveryService deliveryService
    ) {
        this.donorRepository = donorRepository;
        this.donationRepository = donationRepository;
        this.datasetService = datasetService;
        this.analyticsService = analyticsService;
        this.listingService = listingService;
        this.deliveryService = deliveryService;
    }

    public byte[] generateDonorImpactCertificatePdf(User actor) {
        if (actor.getRole() != Role.DONOR && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only Donors or Administrators can download Donor Impact Certificates");
        }

        String orgName = actor.getFullName();
        String orgType = "FoodBridge Partner";
        String city = actor.getCity() != null ? actor.getCity() : "Bengaluru";
        List<FoodDonation> donations;

        if (actor.getRole() == Role.DONOR) {
            Donor donor = donorRepository.findByUserId(actor.getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donor profile not found"));
            orgName = donor.getOrganizationName();
            orgType = donor.getDonorType() != null ? donor.getDonorType() : "Verified Donor";
            donations = donationRepository.findByDonorIdOrderByCreatedAtDesc(donor.getId());
        } else {
            orgName = "FoodBridge Platform Network";
            orgType = "Platform-Wide Impact Summary";
            donations = donationRepository.findAllByOrderByCreatedAtDesc();
        }

        long totalBatches = donations.size();
        long servingsRescued = 0;
        double weightRescuedKg = 0.0;
        double co2PreventedKg = 0.0;
        double waterSavedLiters = 0.0;

        for (FoodDonation d : donations) {
            if (d.getTotalServings() != null && d.getTotalServings() > 0 && d.getRemainingServings() != null) {
                int claimed = Math.max(0, d.getTotalServings() - d.getRemainingServings());
                servingsRescued += claimed;
                if (claimed > 0 && d.getEstimatedWeightKg() != null) {
                    double shareKg = d.getEstimatedWeightKg() * ((double) claimed / d.getTotalServings());
                    weightRescuedKg += shareKg;
                    co2PreventedKg += datasetService.calculateCo2eKg(d.getCategory(), shareKg);
                    waterSavedLiters += datasetService.calculateWaterLiters(d.getCategory(), shareKg);
                }
            }
        }
        weightRescuedKg = Math.round(weightRescuedKg * 10.0) / 10.0;
        co2PreventedKg = Math.round(co2PreventedKg * 10.0) / 10.0;
        long waterRounded = Math.round(waterSavedLiters);
        String certNumber = "FB-CERT-" + LocalDate.now().getYear() + "-" + String.format("%05d", actor.getId());

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 42, 42, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Color emerald = new Color(21, 128, 61);
            Color darkSlate = new Color(15, 23, 42);
            Color orange = new Color(234, 88, 12);
            Color muted = new Color(71, 85, 105);
            Color softTint = new Color(240, 253, 244);

            // Top Brand Header Bar
            PdfPTable banner = new PdfPTable(1);
            banner.setWidthPercentage(100);
            PdfPCell bannerCell = new PdfPCell();
            bannerCell.setBackgroundColor(darkSlate);
            bannerCell.setBorderColor(emerald);
            bannerCell.setBorderWidth(2f);
            bannerCell.setPadding(18f);
            Paragraph brandTitle = new Paragraph("FOODBRIDGE  |  ZERO-WASTE SUSTAINABILITY NETWORK",
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, new Color(74, 222, 128)));
            brandTitle.setAlignment(Element.ALIGN_CENTER);
            Paragraph certTitle = new Paragraph("CERTIFICATE OF SUSTAINABILITY IMPACT",
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 24, Color.WHITE));
            certTitle.setAlignment(Element.ALIGN_CENTER);
            certTitle.setSpacingBefore(6f);
            bannerCell.addElement(brandTitle);
            bannerCell.addElement(certTitle);
            banner.addCell(bannerCell);
            doc.add(banner);

            Paragraph presented = new Paragraph("PROUDLY PRESENTED TO",
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, muted));
            presented.setAlignment(Element.ALIGN_CENTER);
            presented.setSpacingBefore(22f);
            doc.add(presented);

            Paragraph recipient = new Paragraph(orgName,
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 26, emerald));
            recipient.setAlignment(Element.ALIGN_CENTER);
            recipient.setSpacingBefore(4f);
            doc.add(recipient);

            Paragraph sub = new Paragraph(orgType + "  •  " + city,
                    FontFactory.getFont(FontFactory.HELVETICA, 12, muted));
            sub.setAlignment(Element.ALIGN_CENTER);
            sub.setSpacingAfter(18f);
            doc.add(sub);

            Paragraph citation = new Paragraph(
                    "In recognition of measurable contributions toward eliminating preventable food waste, nourishing local communities through verified NGOs, and lowering greenhouse gas emissions.",
                    FontFactory.getFont(FontFactory.HELVETICA, 11, darkSlate));
            citation.setAlignment(Element.ALIGN_CENTER);
            citation.setIndentationLeft(40f);
            citation.setIndentationRight(40f);
            citation.setSpacingAfter(22f);
            doc.add(citation);

            // 4-column Impact Metrics Table
            PdfPTable metrics = new PdfPTable(4);
            metrics.setWidthPercentage(100);
            metrics.setSpacingAfter(22f);
            addMetricCell(metrics, String.format("%,d", servingsRescued), "Est. Meals Redistributed", emerald, softTint);
            addMetricCell(metrics, weightRescuedKg + " kg", "Surplus Food Rescued (" + totalBatches + " batches)", orange, new Color(255, 247, 237));
            addMetricCell(metrics, co2PreventedKg + " kg", "CO2e Emissions Prevented", emerald, softTint);
            addMetricCell(metrics, String.format("%,d L", waterRounded), "Freshwater Footprint Saved", new Color(2, 132, 199), new Color(240, 249, 255));
            doc.add(metrics);

            // Footer Metadata
            PdfPTable footer = new PdfPTable(3);
            footer.setWidthPercentage(100);
            addFooterCell(footer, "Certificate ID", certNumber, Element.ALIGN_LEFT);
            addFooterCell(footer, "Methodology", "FAO / Poore & Nemecek Category Footprint", Element.ALIGN_CENTER);
            addFooterCell(footer, "Issued Date", LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM dd, yyyy")), Element.ALIGN_RIGHT);
            doc.add(footer);

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate impact certificate PDF");
        }
    }

    private void addMetricCell(PdfPTable table, String value, String label, Color accent, Color bg) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(bg);
        cell.setBorderColor(new Color(203, 213, 225));
        cell.setPadding(14f);
        Paragraph v = new Paragraph(value, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 19, accent));
        v.setAlignment(Element.ALIGN_CENTER);
        Paragraph l = new Paragraph(label, FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(51, 65, 85)));
        l.setAlignment(Element.ALIGN_CENTER);
        l.setSpacingBefore(4f);
        cell.addElement(v);
        cell.addElement(l);
        table.addCell(cell);
    }

    private void addFooterCell(PdfPTable table, String title, String val, int align) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(new Color(203, 213, 225));
        cell.setPaddingTop(10f);
        Paragraph p1 = new Paragraph(title.toUpperCase(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, new Color(100, 116, 139)));
        p1.setAlignment(align);
        Paragraph p2 = new Paragraph(val, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new Color(15, 23, 42)));
        p2.setAlignment(align);
        cell.addElement(p1);
        cell.addElement(p2);
        table.addCell(cell);
    }

    public String exportDonationsCsv() {
        List<ListingResponse> list = listingService.browseAvailable(null, null, null, null, true);
        StringBuilder sb = new StringBuilder();
        sb.append("ID,Title,Donor,Category,Dietary,TotalServings,RemainingServings,WeightKg,CO2eKg,WaterLiters,City,Status,PreparedAt,ExpiresAt\n");
        for (ListingResponse l : list) {
            FoodCategory cat = l.category() != null ? l.category() : FoodCategory.COOKED_MEALS;
            double wt = l.estimatedWeightKg() != null ? l.estimatedWeightKg() : 0.0;
            sb.append(csv(l.id())).append(',')
                    .append(csv(l.title())).append(',')
                    .append(csv(l.donorOrganization())).append(',')
                    .append(csv(cat.name())).append(',')
                    .append(csv(l.dietaryType())).append(',')
                    .append(csv(l.totalServings())).append(',')
                    .append(csv(l.remainingServings())).append(',')
                    .append(csv(wt)).append(',')
                    .append(csv(datasetService.calculateCo2eKg(cat, wt))).append(',')
                    .append(csv(Math.round(datasetService.calculateWaterLiters(cat, wt)))).append(',')
                    .append(csv(l.city())).append(',')
                    .append(csv(l.status())).append(',')
                    .append(csv(l.preparedAt())).append(',')
                    .append(csv(l.expiresAt())).append('\n');
        }
        return sb.toString();
    }

    public String exportUsersCsv() {
        List<UserSummary> users = analyticsService.getAllUsers();
        StringBuilder sb = new StringBuilder();
        sb.append("ID,FullName,Email,Role,Organization,City,VerificationStatus,Active,CreatedAt\n");
        for (UserSummary u : users) {
            sb.append(csv(u.id())).append(',')
                    .append(csv(u.fullName())).append(',')
                    .append(csv(u.email())).append(',')
                    .append(csv(u.role())).append(',')
                    .append(csv(u.organizationName())).append(',')
                    .append(csv(u.city())).append(',')
                    .append(csv(u.verificationStatus())).append(',')
                    .append(csv(u.active())).append(',')
                    .append(csv(u.createdAt())).append('\n');
        }
        return sb.toString();
    }

    public String exportDeliveriesCsv() {
        List<DeliveryResponse> deliveries = deliveryService.getAllTasks();
        StringBuilder sb = new StringBuilder();
        sb.append("DeliveryID,DonationTitle,Donor,NGO,Volunteer,Servings,DistanceKm,City,Status,PickedUpAt,DeliveredAt\n");
        for (DeliveryResponse d : deliveries) {
            sb.append(csv(d.id())).append(',')
                    .append(csv(d.listingTitle())).append(',')
                    .append(csv(d.donorOrganization())).append(',')
                    .append(csv(d.ngoOrganization())).append(',')
                    .append(csv(d.volunteerName() != null ? d.volunteerName() : "Unassigned")).append(',')
                    .append(csv(d.servings())).append(',')
                    .append(csv(d.estimatedDistanceKm())).append(',')
                    .append(csv(d.city())).append(',')
                    .append(csv(d.status())).append(',')
                    .append(csv(d.pickedUpAt())).append(',')
                    .append(csv(d.deliveredAt())).append('\n');
        }
        return sb.toString();
    }

    /** RFC-4180 CSV escaping with spreadsheet formula-injection neutralization. */
    private String csv(Object value) {
        if (value == null) return "";
        String s = String.valueOf(value).replace("\r", " ").replace("\n", " ");
        if (!s.isEmpty() && (s.startsWith("=") || s.startsWith("+") || s.startsWith("-") || s.startsWith("@"))) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
