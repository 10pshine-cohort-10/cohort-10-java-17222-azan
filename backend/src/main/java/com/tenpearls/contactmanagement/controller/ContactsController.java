package com.tenpearls.contactmanagement.controller;

import com.tenpearls.contactmanagement.model.Contact;
import com.tenpearls.contactmanagement.model.ContactEmail;
import com.tenpearls.contactmanagement.model.ContactPhone;
import com.tenpearls.contactmanagement.model.User;
import com.tenpearls.contactmanagement.services.ContactCsvService;
import com.tenpearls.contactmanagement.services.ContactService;
import com.tenpearls.contactmanagement.services.CustomUserDetailsService;
import com.tenpearls.contactmanagement.services.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@RestController
@RequestMapping("/api/contact")
@CrossOrigin(origins = "${VITE_REACT_URL:http://localhost:5173}")
public class ContactsController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_EMAILS_PER_CONTACT = 10;
    private static final int MAX_PHONES_PER_CONTACT = 10;
    private static final long MAX_CSV_IMPORT_BYTES = 2L * 1024 * 1024;
    private static final int MAX_IMPORT_ERRORS_RETURNED = 50;

    private final ContactService contactService;
    private final UserService userService;
    private final ContactCsvService contactCsvService;
    private final long maxContactsPerUser;

    public ContactsController(
            ContactService contactService,
            UserService userService,
            ContactCsvService contactCsvService,
            @Value("${contacts.max-per-user:1000}") long maxContactsPerUser) {
        this.contactService = contactService;
        this.userService = userService;
        this.contactCsvService = contactCsvService;
        this.maxContactsPerUser = maxContactsPerUser;
    }

    @PostMapping("/create")
    public ResponseEntity<Map<String, Object>> createContactApi(
            @RequestBody Contact contact,
            Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            if (authentication == null || authentication.getName() == null) {
                response.put("status", "error");
                response.put("message", "Unauthorized");
                return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
            }

            contact.setId(null);

            String validationError = validateAndNormalizeContact(contact, true, true);
            if (validationError != null) {
                response.put("status", "error");
                response.put("message", validationError);
                return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
            }

            Optional<User> owner = resolveAuthenticatedUser(authentication);
            if (owner.isEmpty()) {
                response.put("status", "error");
                response.put("message", "User not found");
                return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
            }
            contact.setUser(owner.get());

            if (contactService.countByUserId(owner.get().getId()) >= maxContactsPerUser) {
                response.put("status", "error");
                response.put("message", "Contact limit reached");
                return new ResponseEntity<>(response, HttpStatus.TOO_MANY_REQUESTS);
            }

            // Check if phone number already exists for this user
            if (contactService.findByUserIdAndPhone(owner.get().getId(), contact.getPhone()).isPresent()) {
                response.put("status", "error");
                response.put("message", "Phone number is already saved");
                return new ResponseEntity<>(response, HttpStatus.CONFLICT);
            }

            // Save contact
            Contact savedContact = contactService.createContact(contact);
            response.put("status", "success");
            response.put("message", "Contact saved successfully");
            response.put("contact", savedContact);
            return new ResponseEntity<>(response, HttpStatus.CREATED);

        } catch (DataIntegrityViolationException e) {
            response.put("status", "error");
            response.put("message", "Phone number is already saved");
            return new ResponseEntity<>(response, HttpStatus.CONFLICT);
        } catch (Exception e) {
            log.error("Saving contact failed", e);
            response.put("status", "error");
            response.put("message", "Saving contact failed");
            return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
        }

    }

    @PutMapping("/update/{id}")
    public ResponseEntity<Map<String, Object>> updateContactApi(
            @PathVariable Long id,
            @RequestBody Map<String, Object> payload,
            Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            if (authentication == null || authentication.getName() == null) {
                response.put("status", "error");
                response.put("message", "Unauthorized");
                return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
            }

            if (payload == null) {
                response.put("status", "error");
                response.put("message", "Invalid request body");
                return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
            }

            Optional<User> owner = resolveAuthenticatedUser(authentication);
            if (owner.isEmpty()) {
                response.put("status", "error");
                response.put("message", "User not found");
                return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
            }

            Optional<Contact> existingOpt = contactService.findByIdAndUserId(id, owner.get().getId());
            if (existingOpt.isEmpty()) {
                response.put("status", "error");
                response.put("message", "Contact not found");
                return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
            }

            Contact existing = existingOpt.get();

            if (payload.containsKey("version") && payload.get("version") != null) {
                Object versionVal = payload.get("version");
                long expectedVersion;
                if (versionVal instanceof Integer || versionVal instanceof Long || versionVal instanceof Short || versionVal instanceof Byte) {
                    expectedVersion = ((Number) versionVal).longValue();
                } else {
                    response.put("status", "error");
                    response.put("message", "Invalid contact version");
                    return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
                }
                long currentVersion = existing.getVersion() != null ? existing.getVersion() : 0L;
                if (expectedVersion != currentVersion) {
                    response.put("status", "error");
                    response.put("message", "Contact was modified by another session. Please reload and try again.");
                    return new ResponseEntity<>(response, HttpStatus.CONFLICT);
                }
            }

            boolean hasName = payload.containsKey("name");
            boolean hasFirstName = payload.containsKey("firstName");
            boolean hasLastName = payload.containsKey("lastName");
            boolean hasTitle = payload.containsKey("title");
            boolean hasEmail = payload.containsKey("email");
            boolean hasPhone = payload.containsKey("phone");
            boolean hasEmails = payload.containsKey("emails");
            boolean hasPhones = payload.containsKey("phones");
            boolean hasAddress = payload.containsKey("address");

            Contact candidate = new Contact();
            if (hasFirstName || hasLastName) {
                candidate.setFirstName(hasFirstName ? textOrNull(payload, "firstName") : existing.getFirstName());
                candidate.setLastName(hasLastName ? textOrNull(payload, "lastName") : existing.getLastName());
                candidate.setName(hasName ? textOrNull(payload, "name") : existing.getName());
            } else if (hasName) {
                String incomingName = textOrNull(payload, "name");
                candidate.setName(incomingName);
                String existingName = trimToNull(existing.getName());
                if (incomingName != null && incomingName.equals(existingName)) {
                    candidate.setFirstName(existing.getFirstName());
                    candidate.setLastName(existing.getLastName());
                } else {
                    candidate.setFirstName(null);
                    candidate.setLastName(null);
                }
            } else {
                candidate.setName(existing.getName());
                candidate.setFirstName(existing.getFirstName());
                candidate.setLastName(existing.getLastName());
            }

            candidate.setTitle(hasTitle ? textOrNull(payload, "title") : existing.getTitle());
            candidate.setAddress(hasAddress ? textOrNull(payload, "address") : null);

            if (hasEmails) {
                String emailsParseError = parseEmailsNode(payload.get("emails"), candidate);
                if (emailsParseError != null) {
                    response.put("status", "error");
                    response.put("message", emailsParseError);
                    return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
                }
                candidate.setEmail(hasEmail ? textOrNull(payload, "email") : null);
            } else {
                List<ContactEmail> mergedEmails = new ArrayList<>();
                if (existing.getEmails() != null) {
                    for (ContactEmail entry : existing.getEmails()) {
                        if (entry != null) {
                            mergedEmails.add(new ContactEmail(entry.getLabel(), entry.getEmail()));
                        }
                    }
                }
                String existingEmail = trimToNull(existing.getEmail());
                String incomingEmail = hasEmail ? textOrNull(payload, "email") : null;
                if (!java.util.Objects.equals(incomingEmail, existingEmail)) {
                    if (incomingEmail == null) {
                        if (mergedEmails.size() <= 1) {
                            mergedEmails.clear();
                        } else {
                            mergedEmails.remove(0);
                        }
                    } else if (mergedEmails.isEmpty()) {
                        mergedEmails.add(new ContactEmail("Personal", incomingEmail));
                    } else {
                        String primaryLabel = mergedEmails.get(0).getLabel();
                        mergedEmails.set(0, new ContactEmail(primaryLabel, incomingEmail));
                    }
                }
                candidate.setEmail(incomingEmail);
                candidate.setEmails(mergedEmails);
            }

            if (hasPhones) {
                String phonesParseError = parsePhonesNode(payload.get("phones"), candidate);
                if (phonesParseError != null) {
                    response.put("status", "error");
                    response.put("message", phonesParseError);
                    return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
                }
                candidate.setPhone(hasPhone ? textOrNull(payload, "phone") : null);
            } else {
                List<ContactPhone> mergedPhones = new ArrayList<>();
                if (existing.getPhones() != null) {
                    for (ContactPhone entry : existing.getPhones()) {
                        if (entry != null) {
                            mergedPhones.add(new ContactPhone(entry.getLabel(), entry.getPhone()));
                        }
                    }
                }
                String existingPhone = trimToNull(existing.getPhone());
                String incomingPhone = hasPhone ? textOrNull(payload, "phone") : existingPhone;
                if (hasPhone && !java.util.Objects.equals(incomingPhone, existingPhone)) {
                    if (incomingPhone == null) {
                        if (mergedPhones.size() <= 1) {
                            mergedPhones.clear();
                        } else {
                            mergedPhones.remove(0);
                        }
                    } else if (mergedPhones.isEmpty()) {
                        mergedPhones.add(new ContactPhone("Personal", incomingPhone));
                    } else {
                        String primaryLabel = mergedPhones.get(0).getLabel();
                        mergedPhones.set(0, new ContactPhone(primaryLabel, incomingPhone));
                    }
                }
                candidate.setPhone(incomingPhone);
                candidate.setPhones(mergedPhones);
            }

            String validationError = validateAndNormalizeContact(candidate, !hasEmails, !hasPhones);
            if (validationError != null) {
                response.put("status", "error");
                response.put("message", validationError);
                return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
            }

            // Check if phone number already belongs to another contact of this user
            Optional<Contact> duplicate = contactService.findByUserIdAndPhone(owner.get().getId(), candidate.getPhone());
            if (duplicate.isPresent() && !duplicate.get().getId().equals(existing.getId())) {
                response.put("status", "error");
                response.put("message", "Phone number is already saved");
                return new ResponseEntity<>(response, HttpStatus.CONFLICT);
            }

            existing.setName(candidate.getName());
            existing.setFirstName(candidate.getFirstName());
            existing.setLastName(candidate.getLastName());
            existing.setTitle(candidate.getTitle());
            existing.setPhone(candidate.getPhone());
            existing.setEmail(candidate.getEmail());
            existing.setEmails(new ArrayList<>(candidate.getEmails()));
            existing.setPhones(new ArrayList<>(candidate.getPhones()));
            existing.setAddress(candidate.getAddress());

            Contact savedContact = contactService.updateContact(existing);
            response.put("status", "success");
            response.put("message", "Contact updated successfully");
            response.put("contact", savedContact);
            return new ResponseEntity<>(response, HttpStatus.OK);

        } catch (ObjectOptimisticLockingFailureException e) {
            response.put("status", "error");
            response.put("message", "Contact was modified by another session. Please reload and try again.");
            return new ResponseEntity<>(response, HttpStatus.CONFLICT);
        } catch (DataIntegrityViolationException e) {
            response.put("status", "error");
            response.put("message", "Phone number is already saved");
            return new ResponseEntity<>(response, HttpStatus.CONFLICT);
        } catch (Exception e) {
            log.error("Updating contact failed", e);
            response.put("status", "error");
            response.put("message", "Updating contact failed");
            return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Map<String, Object>> deleteContactApi(@PathVariable Long id, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();

        try {
            if (authentication == null || authentication.getName() == null) {
                response.put("status", "error");
                response.put("message", "Unauthorized");
                return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
            }

            Optional<User> owner = resolveAuthenticatedUser(authentication);
            if (owner.isEmpty()) {
                response.put("status", "error");
                response.put("message", "User not found");
                return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
            }

            Optional<Contact> existingOpt = contactService.findByIdAndUserId(id, owner.get().getId());
            if (existingOpt.isEmpty()) {
                response.put("status", "error");
                response.put("message", "Contact not found");
                return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
            }

            contactService.deleteContact(existingOpt.get());

            response.put("status", "success");
            response.put("message", "Contact deleted successfully");
            return new ResponseEntity<>(response, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Deleting contact failed", e);
            response.put("status", "error");
            response.put("message", "Deleting contact failed");
            return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/getAll")
    public ResponseEntity<Map<String, Object>> getAllContactsApi(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            Authentication authentication) {
        Map<String, Object> response = new HashMap<>();

        try {
            if (authentication == null || authentication.getName() == null) {
                response.put("status", "error");
                response.put("message", "Unauthorized");
                return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
            }

            if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
                response.put("status", "error");
                response.put("message", "Invalid pagination parameters");
                return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
            }

            Optional<User> owner = resolveAuthenticatedUser(authentication);
            if (owner.isEmpty()) {
                response.put("status", "error");
                response.put("message", "User not found");
                return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
            }

            Page<Contact> contactPage = contactService.getAllContactsByUserId(
                    owner.get().getId(), PageRequest.of(page, size));
            response.put("status", "success");
            response.put("contacts", contactPage.getContent());
            response.put("page", contactPage.getNumber());
            response.put("size", contactPage.getSize());
            response.put("numberOfElements", contactPage.getNumberOfElements());
            response.put("totalElements", contactPage.getTotalElements());
            response.put("totalPages", contactPage.getTotalPages());
            response.put("first", contactPage.isFirst());
            response.put("last", contactPage.isLast());
            response.put("hasNext", contactPage.hasNext());
            response.put("hasPrevious", contactPage.hasPrevious());
            response.put("empty", contactPage.isEmpty());
            return new ResponseEntity<>(response, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Fetching contacts failed", e);
            response.put("status", "error");
            response.put("message", "Fetching contacts failed");
            return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/export")
    public ResponseEntity<?> exportContactsCsvApi(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("status", "error", "message", "Unauthorized"));
        }

        Optional<User> owner = resolveAuthenticatedUser(authentication);
        if (owner.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("status", "error", "message", "User not found"));
        }

        List<Contact> contacts = contactService.getAllContactsByUserId(owner.get().getId());
        String csv = contactCsvService.exportContactsToCsv(contacts);
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment().filename("contacts.csv").build());
        headers.add("X-Content-Type-Options", "nosniff");

        log.info("Exported {} contact(s) to CSV for userId={}", contacts.size(), owner.get().getId());
        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> importContactsCsvApi(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        Map<String, Object> response = new HashMap<>();

        if (authentication == null || authentication.getName() == null) {
            response.put("status", "error");
            response.put("message", "Unauthorized");
            return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
        }

        if (file == null || file.isEmpty()) {
            response.put("status", "error");
            response.put("message", "CSV file is required and must not be empty");
            return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
        }

        if (file.getSize() > MAX_CSV_IMPORT_BYTES) {
            response.put("status", "error");
            response.put("message", "CSV file must not exceed 2 MB");
            return new ResponseEntity<>(response, HttpStatus.PAYLOAD_TOO_LARGE);
        }

        String originalName = file.getOriginalFilename() != null
                ? file.getOriginalFilename().toLowerCase(Locale.ROOT)
                : "";
        String contentType = file.getContentType() != null
                ? file.getContentType().toLowerCase(Locale.ROOT)
                : "";
        boolean validCsvFile = originalName.endsWith(".csv")
                || contentType.contains("csv")
                || contentType.equals("text/plain");
        if (!validCsvFile) {
            response.put("status", "error");
            response.put("message", "Only CSV files are supported");
            return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
        }

        Optional<User> owner = resolveAuthenticatedUser(authentication);
        if (owner.isEmpty()) {
            response.put("status", "error");
            response.put("message", "User not found");
            return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
        }

        String csvContent;
        try {
            csvContent = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            log.error("Reading uploaded CSV file failed for userId={}", owner.get().getId(), ex);
            response.put("status", "error");
            response.put("message", "Unable to read uploaded CSV file");
            return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
        }

        int maxRows = (int) Math.min(Math.max(maxContactsPerUser, 1L), 1000L);
        List<ContactCsvService.ParsedCsvRow> parsedRows = contactCsvService.parseContactsCsv(csvContent, maxRows);

        Set<String> existingPhones = new HashSet<>(contactService.getAllPhonesByUserId(owner.get().getId()));
        long remainingQuota = Math.max(0L, maxContactsPerUser - existingPhones.size());

        List<Contact> toSave = new ArrayList<>();
        List<Map<String, Object>> rowErrors = new ArrayList<>();
        int skippedCount = 0;

        for (ContactCsvService.ParsedCsvRow parsedRow : parsedRows) {
            Contact candidate = parsedRow.contact();
            candidate.setId(null);

            String validationError = validateAndNormalizeContact(candidate, true, true);
            if (validationError != null) {
                skippedCount++;
                addRowError(rowErrors, parsedRow.rowNumber(), validationError);
                continue;
            }

            if (existingPhones.contains(candidate.getPhone())) {
                skippedCount++;
                addRowError(rowErrors, parsedRow.rowNumber(), "Duplicate phone number");
                continue;
            }

            if (toSave.size() >= remainingQuota) {
                skippedCount++;
                addRowError(rowErrors, parsedRow.rowNumber(), "Contact limit reached");
                continue;
            }

            candidate.setUser(owner.get());
            existingPhones.add(candidate.getPhone());
            toSave.add(candidate);
        }

        int importedCount = 0;
        if (!toSave.isEmpty()) {
            try {
                importedCount = contactService.createContacts(toSave).size();
            } catch (DataIntegrityViolationException ex) {
                log.warn("Bulk CSV import encountered integrity conflict for userId={}", owner.get().getId());
                response.put("status", "error");
                response.put("message", "One or more imported contacts conflict with existing phone numbers");
                return new ResponseEntity<>(response, HttpStatus.CONFLICT);
            }
        }

        log.info("Imported {} contact(s), skipped {} for userId={}", importedCount, skippedCount, owner.get().getId());
        response.put("status", "success");
        response.put("message", "Imported " + importedCount + " contact(s), skipped " + skippedCount);
        response.put("importedCount", importedCount);
        response.put("skippedCount", skippedCount);
        response.put("errors", rowErrors);
        return ResponseEntity.ok(response);
    }

    private void addRowError(List<Map<String, Object>> errors, int rowNumber, String message) {
        if (errors.size() >= MAX_IMPORT_ERRORS_RETURNED) {
            return;
        }
        Map<String, Object> err = new HashMap<>();
        err.put("row", rowNumber);
        err.put("message", message);
        errors.add(err);
    }

    @DeleteMapping("/delete-all")
    public ResponseEntity<Map<String, Object>> deleteAllContactsApi(Authentication authentication) {
        Map<String, Object> response = new HashMap<>();

        try {
            if (authentication == null || authentication.getName() == null) {
                response.put("status", "error");
                response.put("message", "Unauthorized");
                return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
            }

            Optional<User> owner = resolveAuthenticatedUser(authentication);
            if (owner.isEmpty()) {
                response.put("status", "error");
                response.put("message", "User not found");
                return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
            }

            int deletedCount = contactService.deleteAllContactsByUserId(owner.get().getId());
            response.put("status", "success");
            response.put("message", "All contacts deleted successfully");
            response.put("deletedCount", deletedCount);
            return new ResponseEntity<>(response, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Deleting all contacts failed", e);
            response.put("status", "error");
            response.put("message", "Deleting all contacts failed");
            return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private String validateAndNormalizeContact(Contact contact, boolean fallbackEmailList, boolean fallbackPhoneList) {
        String firstName = trimToNull(contact.getFirstName());
        String lastName = trimToNull(contact.getLastName());
        String title = trimToNull(contact.getTitle());
        String name = trimToNull(contact.getName());
        String email = trimToNull(contact.getEmail());
        String phone = trimToNull(contact.getPhone());
        String address = trimToNull(contact.getAddress());

        boolean explicitStructuredName = firstName != null || lastName != null;
        if (explicitStructuredName) {
            name = ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
        } else if (name != null) {
            int spaceIndex = name.indexOf(' ');
            String inferredFirst = spaceIndex > 0 ? name.substring(0, spaceIndex).trim() : name;
            String inferredLast = spaceIndex > 0 ? trimToNull(name.substring(spaceIndex + 1)) : null;
            if (inferredFirst.length() <= 50 && (inferredLast == null || inferredLast.length() <= 50)) {
                firstName = inferredFirst;
                lastName = inferredLast;
            } else {
                firstName = null;
                lastName = null;
            }
        }

        List<ContactEmail> cleanEmails = new ArrayList<>();
        if (contact.getEmails() != null) {
            if (contact.getEmails().size() > MAX_EMAILS_PER_CONTACT) {
                return "At most " + MAX_EMAILS_PER_CONTACT + " email addresses are allowed per contact";
            }
            for (ContactEmail entry : contact.getEmails()) {
                if (entry == null) continue;
                String value = trimToNull(entry.getEmail());
                if (value == null) continue;
                String label = trimToNull(entry.getLabel());
                if (label == null) label = "Personal";
                if (label.length() > 30) return "Email label must not exceed 30 characters";
                if (value.length() > 100) return "Email must not exceed 100 characters";
                cleanEmails.add(new ContactEmail(label, value));
            }
        }
        if (cleanEmails.isEmpty() && fallbackEmailList && email != null) {
            cleanEmails.add(new ContactEmail("Personal", email));
        }
        if (!cleanEmails.isEmpty()) {
            email = cleanEmails.get(0).getEmail();
        } else if (!fallbackEmailList) {
            email = null;
        }

        List<ContactPhone> cleanPhones = new ArrayList<>();
        if (contact.getPhones() != null) {
            if (contact.getPhones().size() > MAX_PHONES_PER_CONTACT) {
                return "At most " + MAX_PHONES_PER_CONTACT + " phone numbers are allowed per contact";
            }
            for (ContactPhone entry : contact.getPhones()) {
                if (entry == null) continue;
                String value = trimToNull(entry.getPhone());
                if (value == null) continue;
                String label = trimToNull(entry.getLabel());
                if (label == null) label = "Personal";
                if (label.length() > 30) return "Phone label must not exceed 30 characters";
                if (value.length() > 20) return "Phone must not exceed 20 characters";
                cleanPhones.add(new ContactPhone(label, value));
            }
        }
        if (cleanPhones.isEmpty() && fallbackPhoneList && phone != null) {
            cleanPhones.add(new ContactPhone("Personal", phone));
        }
        if (!cleanPhones.isEmpty()) {
            phone = cleanPhones.get(0).getPhone();
        } else if (!fallbackPhoneList) {
            phone = null;
        }

        if (name == null || phone == null) {
            return "Name and phone number are required";
        }
        if (explicitStructuredName && firstName != null && firstName.length() > 50) {
            return "First name must not exceed 50 characters";
        }
        if (explicitStructuredName && lastName != null && lastName.length() > 50) {
            return "Last name must not exceed 50 characters";
        }
        if (title != null && title.length() > 100) {
            return "Title must not exceed 100 characters";
        }
        if (name.length() > 100) {
            return "Name must not exceed 100 characters";
        }
        if (phone.length() > 20) {
            return "Phone must not exceed 20 characters";
        }
        if (email != null && email.length() > 100) {
            return "Email must not exceed 100 characters";
        }
        if (address != null && address.length() > 255) {
            return "Address must not exceed 255 characters";
        }

        contact.setName(name);
        contact.setFirstName(firstName);
        contact.setLastName(lastName);
        contact.setTitle(title);
        contact.setEmail(email);
        contact.setPhone(phone);
        contact.setEmails(cleanEmails);
        contact.setPhones(cleanPhones);
        contact.setAddress(address);
        return null;
    }

    private Optional<User> resolveAuthenticatedUser(Authentication authentication) {
        if (authentication == null) {
            return Optional.empty();
        }
        if (authentication.getPrincipal() instanceof CustomUserDetailsService.CustomUserDetails customUserDetails) {
            return userService.getById(customUserDetails.getUserId());
        }
        if (authentication.getName() == null || authentication.getName().trim().isEmpty()) {
            return Optional.empty();
        }
        try {
            return userService.getById(Long.valueOf(authentication.getName().trim()));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    private String parseEmailsNode(Object emailsValue, Contact target) {
        List<ContactEmail> parsed = new ArrayList<>();
        if (emailsValue != null) {
            if (!(emailsValue instanceof List<?> list)) {
                return "Emails must be a list";
            }
            if (list.size() > MAX_EMAILS_PER_CONTACT) {
                return "At most " + MAX_EMAILS_PER_CONTACT + " email addresses are allowed per contact";
            }
            for (Object item : list) {
                if (item == null) continue;
                if (!(item instanceof Map<?, ?> itemMap)) {
                    return "Each email entry must be an object";
                }
                parsed.add(new ContactEmail(textOrNull(itemMap, "label"), textOrNull(itemMap, "email")));
            }
        }
        target.setEmails(parsed);
        return null;
    }

    private String parsePhonesNode(Object phonesValue, Contact target) {
        List<ContactPhone> parsed = new ArrayList<>();
        if (phonesValue != null) {
            if (!(phonesValue instanceof List<?> list)) {
                return "Phones must be a list";
            }
            if (list.size() > MAX_PHONES_PER_CONTACT) {
                return "At most " + MAX_PHONES_PER_CONTACT + " phone numbers are allowed per contact";
            }
            for (Object item : list) {
                if (item == null) continue;
                if (!(item instanceof Map<?, ?> itemMap)) {
                    return "Each phone entry must be an object";
                }
                parsed.add(new ContactPhone(textOrNull(itemMap, "label"), textOrNull(itemMap, "phone")));
            }
        }
        target.setPhones(parsed);
        return null;
    }

    private String textOrNull(Map<?, ?> map, String fieldName) {
        Object value = map.get(fieldName);
        if (value == null) {
            return null;
        }
        return trimToNull(String.valueOf(value));
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

}



