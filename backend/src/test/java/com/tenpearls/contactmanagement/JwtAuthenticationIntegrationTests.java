package com.tenpearls.contactmanagement;

import com.jayway.jsonpath.JsonPath;
import com.tenpearls.contactmanagement.repository.ContactsRepository;
import com.tenpearls.contactmanagement.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class JwtAuthenticationIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ContactsRepository contactsRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private com.tenpearls.contactmanagement.utils.JwtUtil jwtUtil;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        contactsRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/user/health"))
                .andExpect(status().isOk());
    }

    @Test
    void protectedEndpointRejectsMissingAndInvalidTokens() throws Exception {
        String payload = """
                {"currentPassword":"oldPassword123","password":"newPassword123"}
                """;

        mockMvc.perform(put("/user/update-pwd")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/user/update-pwd")
                        .header("Authorization", "Bearer invalid.jwt.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginReturnsJwtAndAllowsProtectedEndpointAccess() throws Exception {
        String registerPayload = """
                {"name":"Azan","email":"azan@example.com","password":"password123"}
                """;
        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated());

        String loginPayload = """
                {"email":"azan@example.com","password":"password123"}
                """;
        MvcResult loginResult = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.token").isString())
                .andReturn();

        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.token");
        assertNotNull(token);
        assertFalse(token.isBlank());

        mockMvc.perform(get("/user/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.user.name").value("Azan"))
                .andExpect(jsonPath("$.user.email").value("azan@example.com"));

        String updatePwdPayload = """
                {"currentPassword":"password123","password":"newPassword456"}
                """;
        mockMvc.perform(put("/user/update-pwd")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePwdPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));

        // Old token must be revoked after password change
        mockMvc.perform(get("/user/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/contact/getAll")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        // Verify login works with the updated password and new token works
        String updatedLoginPayload = """
                {"email":"azan@example.com","password":"newPassword456"}
                """;
        MvcResult newLoginResult = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatedLoginPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andReturn();

        String newToken = JsonPath.read(newLoginResult.getResponse().getContentAsString(), "$.token");
        mockMvc.perform(get("/user/me")
                        .header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }

    @Test
    void createContactValidatesAndTrimsAddressAndGetAllPaginates() throws Exception {
        String registerPayload = """
                {"name":"Azan","email":"contacts@example.com","password":"password123"}
                """;
        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"contacts@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.token");

        // Rejects address > 255 characters
        String tooLongAddress = "a".repeat(256);
        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Too Long","phone":"111111","address":"%s"}
                                """.formatted(tooLongAddress)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Address must not exceed 255 characters"));

        // Preserves null address
        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"No Address","phone":"222222"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contact.address").doesNotExist());

        // Trims address and allows exactly 255 characters
        String exactAddress = "b".repeat(255);
        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Exact Address","phone":"333333","address":"  %s  "}
                                """.formatted(exactAddress)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contact.address").value(exactAddress));

        // Pagination bounds and metadata
        mockMvc.perform(get("/api/contact/getAll?page=0&size=1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contacts.length()").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/contact/getAll?page=0&size=101")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerAndLoginWithPhoneNumberWorksForProfileAndContacts() throws Exception {
        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Phone User","phone":"+923001234567","password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.phone").value("+923001234567"));

        MvcResult loginResult = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone":"+923001234567","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.user.phone").value("+923001234567"))
                .andReturn();

        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.token");

        mockMvc.perform(get("/user/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.name").value("Phone User"))
                .andExpect(jsonPath("$.user.phone").value("+923001234567"));

        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Saved Friend","phone":"03009998888"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void phoneOnlyTokenRemainsBoundWhenAnotherAccountUsesSameStringAsEmail() throws Exception {
        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Phone Owner","phone":"+923001112233","password":"password123"}
                                """))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone":"+923001112233","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String phoneOwnerToken = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.token");

        // Another user registers using the exact same string in the email column
        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Impostor","email":"+923001112233","password":"password456"}
                                """))
                .andExpect(status().isCreated());

        // Original token must still resolve to Phone Owner, not Impostor
        mockMvc.perform(get("/user/me")
                        .header("Authorization", "Bearer " + phoneOwnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.name").value("Phone Owner"))
                .andExpect(jsonPath("$.user.phone").value("+923001112233"));

        // Phone Owner must still be able to sign in explicitly via phone field
        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone":"+923001112233","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.name").value("Phone Owner"));

        // Legacy bare numeric subject token must be rejected even if it matches a real user ID
        Long phoneOwnerId = userRepository.findByPhone("+923001112233").orElseThrow().getId();
        String legacyNumericToken = jwtUtil.generateToken(String.valueOf(phoneOwnerId), 0);
        mockMvc.perform(get("/user/me")
                        .header("Authorization", "Bearer " + legacyNumericToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void legacyNameInferenceAndCollectionLimitsAndUpdatePreservationAndOptimisticLock() throws Exception {
        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Azan","email":"update-test@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"update-test@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.token");

        // Legacy single-string name over 50 chars is preserved with null firstName/lastName
        String longSingleName = "A".repeat(60);
        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","phone":"1000000001"}
                                """.formatted(longSingleName)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contact.name").value(longSingleName))
                .andExpect(jsonPath("$.contact.firstName").doesNotExist())
                .andExpect(jsonPath("$.contact.lastName").doesNotExist());

        // Explicit firstName over 50 chars is still rejected
        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","phone":"1000000002"}
                                """.formatted("B".repeat(51))))
                .andExpect(status().isBadRequest());

        // Rejects more than 10 emails
        StringBuilder tooManyEmails = new StringBuilder("[");
        for (int i = 0; i < 11; i++) {
            if (i > 0) tooManyEmails.append(",");
            tooManyEmails.append("{\"label\":\"Work\",\"email\":\"e").append(i).append("@example.com\"}");
        }
        tooManyEmails.append("]");
        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Too Many Emails","phone":"1000000003","emails":%s}
                                """.formatted(tooManyEmails)))
                .andExpect(status().isBadRequest());

        // Create enriched contact
        MvcResult createResult = mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName":"Jane",
                                  "lastName":"Doe",
                                  "title":"Engineer",
                                  "emails":[
                                    {"label":"Work","email":"jane.work@example.com"},
                                    {"label":"Home","email":"jane.home@example.com"}
                                  ],
                                  "phones":[
                                    {"label":"Mobile","phone":"03001111111"},
                                    {"label":"Office","phone":"02111111111"}
                                  ],
                                  "address":"Old Street"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        Integer contactId = JsonPath.read(createResult.getResponse().getContentAsString(), "$.contact.id");
        Integer initialVersion = JsonPath.read(createResult.getResponse().getContentAsString(), "$.contact.version");

        // Legacy scalar-only update preserves title, secondary entries, and custom labels
        mockMvc.perform(put("/api/contact/update/" + contactId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"Jane Doe",
                                  "phone":"03001111111",
                                  "email":"jane.work@example.com",
                                  "address":"New Street"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contact.title").value("Engineer"))
                .andExpect(jsonPath("$.contact.address").value("New Street"))
                .andExpect(jsonPath("$.contact.emails.length()").value(2))
                .andExpect(jsonPath("$.contact.emails[0].label").value("Work"))
                .andExpect(jsonPath("$.contact.phones.length()").value(2))
                .andExpect(jsonPath("$.contact.phones[0].label").value("Mobile"));

        // Stale version update is rejected with 409 Conflict
        mockMvc.perform(put("/api/contact/update/" + contactId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version":%d,
                                  "name":"Jane Doe",
                                  "phone":"03001111111",
                                  "address":"Stale Street"
                                }
                                """.formatted(initialVersion)))
                .andExpect(status().isConflict());

        // Legacy PUT omitting optional scalar address clears address while preserving title & secondary phone
        mockMvc.perform(put("/api/contact/update/" + contactId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"Jane Doe",
                                  "phone":"03001111111"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contact.address").doesNotExist())
                .andExpect(jsonPath("$.contact.title").value("Engineer"))
                .andExpect(jsonPath("$.contact.phones.length()").value(2));
    }

    @Test
    void globalExceptionHandlerHandlesBadJsonAndMethodNotAllowed() throws Exception {
        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Invalid request payload"))
                .andExpect(jsonPath("$.timestamp").isString());

        mockMvc.perform(post("/user/health"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Request method not supported"));
    }

    @Test
    void csvExportImportAndEnrichedPaginationWorkEndToEnd() throws Exception {
        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"CSV User","email":"csv@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"csv@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.token");

        // Create two contacts including comma/quote, labeled multi-values, and formula-like title
        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName":"Alice",
                                  "lastName":"Smith",
                                  "title":"=SUM(1,2)",
                                  "emails":[
                                    {"label":"Work","email":"alice@work.com"},
                                    {"label":"Personal","email":"alice@home.com"}
                                  ],
                                  "phones":[
                                    {"label":"Mobile","phone":"+923001112222"},
                                    {"label":"Home","phone":"0213334444"}
                                  ],
                                  "address":"12, Main \\"North\\" Street"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/contact/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bob Jones","phone":"03005556666"}
                                """))
                .andExpect(status().isCreated());

        // Verify enriched pagination metadata on page 0 and page 1
        mockMvc.perform(get("/api/contact/getAll?page=0&size=1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numberOfElements").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false))
                .andExpect(jsonPath("$.empty").value(false))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/contact/getAll?page=1&size=1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));

        // Export CSV and verify headers + formula neutralization + preserved phone prefix
        MvcResult exportResult = mockMvc.perform(get("/api/contact/export")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("contacts.csv")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn();

        String exportedCsv = exportResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(exportedCsv.contains("'=SUM(1,2)"));
        assertTrue(exportedCsv.contains("+923001112222"));
        assertTrue(exportedCsv.contains("Work:alice@work.com;Personal:alice@home.com"));
        assertTrue(exportedCsv.contains("\"12, Main \"\"North\"\" Street\""));

        // Import CSV: 1 valid new contact, 1 duplicate existing phone, 1 missing phone error
        String importCsv = """
                firstName,lastName,title,email,phone,address
                Charlie,Brown,Designer,charlie@example.com,03007778888,"Apt 4, Road 2"
                Alice,Dup,QA,alice@dup.com,+923001112222,Somewhere
                NoPhone,User,Dev,nophone@example.com,,Nowhere
                """;
        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "contacts.csv", "text/csv", importCsv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/contact/import")
                        .file(csvFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.importedCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(2))
                .andExpect(jsonPath("$.errors.length()").value(2));

        // Reject missing required header cleanly via GlobalExceptionHandler
        MockMultipartFile badHeaderFile = new MockMultipartFile(
                "file", "bad.csv", "text/csv", "foo,bar\n1,2\n".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/contact/import")
                        .file(badHeaderFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.timestamp").isString());

        // Reject empty file
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file", "empty.csv", "text/csv", new byte[0]);
        mockMvc.perform(multipart("/api/contact/import")
                        .file(emptyFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));
    }
}
