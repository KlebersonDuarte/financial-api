package com.example.financial_api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

// Starts the WHOLE application (controllers, security, JPA, validation) with an in-memory
// H2 database and talks to it through HTTP-like requests. Each test registers its own users
// with unique emails and its own asset symbols, so tests do not interfere with each other.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FinancialApiIntegrationTest {

    private static final String PASSWORD = "Senha1234";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // ---------------------------------------------------------------- helpers

    private JsonNode call(MockHttpServletRequestBuilder request, String token, Object body, int expectedStatus)
            throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }

        MvcResult result = mockMvc.perform(request)
                .andExpect(MockMvcResultMatchers.status().is(expectedStatus))
                .andReturn();

        String content = result.getResponse().getContentAsString();
        return content.isBlank() ? objectMapper.nullNode() : objectMapper.readTree(content);
    }

    private JsonNode get(String url, String token, int expectedStatus) throws Exception {
        return call(MockMvcRequestBuilders.get(url), token, null, expectedStatus);
    }

    private JsonNode post(String url, String token, Object body, int expectedStatus) throws Exception {
        return call(MockMvcRequestBuilders.post(url), token, body, expectedStatus);
    }

    private JsonNode put(String url, String token, Object body, int expectedStatus) throws Exception {
        return call(MockMvcRequestBuilders.put(url), token, body, expectedStatus);
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private static String uniqueSymbol() {
        return "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    private String registerAndLogin(String email) throws Exception {
        post("/api/v1/auth/register", null, Map.of("name", "Test User", "email", email, "password", PASSWORD), 201);
        return login(email, PASSWORD);
    }

    private String login(String email, String password) throws Exception {
        JsonNode body = post("/api/v1/auth/login", null, Map.of("email", email, "password", password), 200);
        return body.get("accessToken").asText();
    }

    private String adminToken() throws Exception {
        return login("admin@example.com", "Admin1234"); // created by AdminSeeder from application-test.yml
    }

    private long createAccount(String token) throws Exception {
        return post("/api/v1/accounts", token, Map.of("name", "Main account"), 201).get("id").asLong();
    }

    private void createAsset(String adminToken, String symbol, String price) throws Exception {
        post("/api/v1/assets", adminToken, Map.of("symbol", symbol, "name", "Test asset " + symbol, "price", new BigDecimal(price)), 201);
    }

    private void setPrice(String adminToken, String symbol, String price) throws Exception {
        put("/api/v1/assets/" + symbol + "/price", adminToken, Map.of("price", new BigDecimal(price)), 200);
    }

    private void deposit(String token, long accountId, String amount) throws Exception {
        post("/api/v1/accounts/" + accountId + "/deposits", token, Map.of("amount", new BigDecimal(amount)), 201);
    }

    private JsonNode order(String token, long accountId, String symbol, String type, long quantity, int expectedStatus)
            throws Exception {
        return post("/api/v1/accounts/" + accountId + "/orders", token,
                Map.of("symbol", symbol, "type", type, "quantity", quantity), expectedStatus);
    }

    private static void assertMoney(JsonNode node, String expected) {
        assertThat(node.decimalValue()).isEqualByComparingTo(expected);
    }

    // ------------------------------------------------------------------ tests

    @Test
    void healthAndApiDocsArePublic() throws Exception {
        assertThat(get("/api/v1/health", null, 200).get("status").asText()).isEqualTo("UP");
        assertThat(get("/v3/api-docs", null, 200).has("openapi")).isTrue();
    }

    @Test
    void protectedRoutesNeedAValidToken() throws Exception {
        JsonNode noToken = get("/api/v1/accounts", null, 401);
        assertThat(noToken.get("code").asText()).isEqualTo("UNAUTHORIZED");

        get("/api/v1/accounts", "this.is.not-a-valid-token", 401);
    }

    @Test
    void registerLoginAndProfile() throws Exception {
        String email = uniqueEmail();

        JsonNode created = post("/api/v1/auth/register", null,
                Map.of("name", "Ana Lima", "email", email.toUpperCase(), "password", PASSWORD), 201);
        assertThat(created.get("email").asText()).isEqualTo(email); // stored in lower case
        assertThat(created.get("role").asText()).isEqualTo("USER");
        assertThat(created.has("passwordHash")).isFalse(); // the hash never leaves the API
        assertThat(created.has("password")).isFalse();

        JsonNode loggedIn = post("/api/v1/auth/login", null, Map.of("email", email, "password", PASSWORD), 200);
        assertThat(loggedIn.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(loggedIn.get("expiresIn").asLong()).isEqualTo(3600);

        JsonNode me = get("/api/v1/users/me", loggedIn.get("accessToken").asText(), 200);
        assertThat(me.get("email").asText()).isEqualTo(email);
        assertThat(me.get("name").asText()).isEqualTo("Ana Lima");
    }

    @Test
    void registrationRules() throws Exception {
        String email = uniqueEmail();
        post("/api/v1/auth/register", null, Map.of("name", "Ana", "email", email, "password", PASSWORD), 201);

        JsonNode duplicate = post("/api/v1/auth/register", null,
                Map.of("name", "Ana", "email", email, "password", PASSWORD), 409);
        assertThat(duplicate.get("code").asText()).isEqualTo("EMAIL_ALREADY_REGISTERED");

        JsonNode weak = post("/api/v1/auth/register", null,
                Map.of("name", "Ana", "email", uniqueEmail(), "password", "weak"), 400);
        assertThat(weak.get("code").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(weak.get("errors").has("password")).isTrue();

        JsonNode invalid = post("/api/v1/auth/register", null,
                Map.of("name", "", "email", "not-an-email", "password", PASSWORD), 400);
        assertThat(invalid.get("errors").has("name")).isTrue();
        assertThat(invalid.get("errors").has("email")).isTrue();

        post("/api/v1/auth/register", null, Map.of("name", "Ana"), 400); // missing fields
    }

    @Test
    void loginFailuresDoNotRevealWhichPartWasWrong() throws Exception {
        String email = uniqueEmail();
        post("/api/v1/auth/register", null, Map.of("name", "Ana", "email", email, "password", PASSWORD), 201);

        JsonNode wrongPassword = post("/api/v1/auth/login", null, Map.of("email", email, "password", "Wrong1234"), 401);
        JsonNode unknownEmail = post("/api/v1/auth/login", null,
                Map.of("email", uniqueEmail(), "password", PASSWORD), 401);

        assertThat(wrongPassword.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(unknownEmail.get("detail").asText()).isEqualTo(wrongPassword.get("detail").asText());
    }

    @Test
    void depositsWithdrawalsAndTheStatement() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long accountId = createAccount(token);

        assertMoney(get("/api/v1/accounts/" + accountId, token, 200).get("balance"), "0.00");

        deposit(token, accountId, "1000.50");
        JsonNode withdrawal = post("/api/v1/accounts/" + accountId + "/withdrawals", token,
                Map.of("amount", new BigDecimal("200.25"), "description", "Rent"), 201);
        assertThat(withdrawal.get("type").asText()).isEqualTo("WITHDRAWAL");
        assertMoney(withdrawal.get("balanceAfter"), "800.25");

        assertMoney(get("/api/v1/accounts/" + accountId, token, 200).get("balance"), "800.25");

        // The statement: newest first, filterable and paginated
        JsonNode statement = get("/api/v1/accounts/" + accountId + "/transactions", token, 200);
        assertThat(statement.get("totalElements").asInt()).isEqualTo(2);
        assertThat(statement.get("content").get(0).get("type").asText()).isEqualTo("WITHDRAWAL");
        assertThat(statement.get("content").get(0).get("description").asText()).isEqualTo("Rent");
        assertThat(statement.get("content").get(1).get("type").asText()).isEqualTo("DEPOSIT");

        JsonNode onlyDeposits = get("/api/v1/accounts/" + accountId + "/transactions?type=DEPOSIT", token, 200);
        assertThat(onlyDeposits.get("totalElements").asInt()).isEqualTo(1);

        JsonNode firstPage = get("/api/v1/accounts/" + accountId + "/transactions?size=1&page=0", token, 200);
        assertThat(firstPage.get("content").size()).isEqualTo(1);
        assertThat(firstPage.get("totalPages").asInt()).isEqualTo(2);
    }

    @Test
    void cannotWithdrawMoreThanTheBalance() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long accountId = createAccount(token);
        deposit(token, accountId, "100.00");

        JsonNode rejected = post("/api/v1/accounts/" + accountId + "/withdrawals", token,
                Map.of("amount", new BigDecimal("100.01")), 422);
        assertThat(rejected.get("code").asText()).isEqualTo("INSUFFICIENT_FUNDS");

        assertMoney(get("/api/v1/accounts/" + accountId, token, 200).get("balance"), "100.00"); // unchanged
        assertThat(get("/api/v1/accounts/" + accountId + "/transactions", token, 200).get("totalElements").asInt())
                .isEqualTo(1); // the failed attempt left no trace
    }

    @Test
    void invalidAmountsAreRejected() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long accountId = createAccount(token);
        String url = "/api/v1/accounts/" + accountId + "/deposits";

        post(url, token, Map.of("amount", new BigDecimal("-10")), 400);
        post(url, token, Map.of("amount", BigDecimal.ZERO), 400);
        post(url, token, Map.of("amount", new BigDecimal("10.123")), 400); // 3 decimal places
        post(url, token, Map.of("description", "no amount"), 400);
        post("/api/v1/accounts/abc/deposits", token, Map.of("amount", BigDecimal.TEN), 400); // not a number

        assertMoney(get("/api/v1/accounts/" + accountId, token, 200).get("balance"), "0.00");
    }

    @Test
    void usersCannotSeeOrTouchEachOthersAccounts() throws Exception {
        String ana = registerAndLogin(uniqueEmail());
        String bruno = registerAndLogin(uniqueEmail());
        long anaAccount = createAccount(ana);
        deposit(ana, anaAccount, "500.00");

        // 404 (not 403): Bruno cannot even find out that the account exists
        get("/api/v1/accounts/" + anaAccount, bruno, 404);
        get("/api/v1/accounts/" + anaAccount + "/transactions", bruno, 404);
        get("/api/v1/accounts/" + anaAccount + "/portfolio", bruno, 404);
        post("/api/v1/accounts/" + anaAccount + "/deposits", bruno, Map.of("amount", BigDecimal.TEN), 404);
        post("/api/v1/accounts/" + anaAccount + "/withdrawals", bruno, Map.of("amount", BigDecimal.ONE), 404);

        assertThat(get("/api/v1/accounts", bruno, 200).size()).isEqualTo(0);
        assertMoney(get("/api/v1/accounts/" + anaAccount, ana, 200).get("balance"), "500.00");
    }

    @Test
    void onlyAdminsManageAssets() throws Exception {
        String user = registerAndLogin(uniqueEmail());
        String admin = adminToken();
        String symbol = uniqueSymbol();
        Map<String, Object> body = Map.of("symbol", symbol, "name", "Test asset", "price", new BigDecimal("12.34"));

        JsonNode denied = post("/api/v1/assets", user, body, 403);
        assertThat(denied.get("code").asText()).isEqualTo("ACCESS_DENIED");

        JsonNode created = post("/api/v1/assets", admin, body, 201);
        assertThat(created.get("symbol").asText()).isEqualTo(symbol);
        assertMoney(created.get("price"), "12.34");

        post("/api/v1/assets", admin, body, 409);

        // Any logged user can read, case-insensitively
        assertMoney(get("/api/v1/assets/" + symbol.toLowerCase(), user, 200).get("price"), "12.34");
        assertThat(get("/api/v1/assets?search=" + symbol.substring(0, 6), user, 200).size()).isEqualTo(1);

        put("/api/v1/assets/" + symbol + "/price", user, Map.of("price", BigDecimal.TEN), 403);
        setPrice(admin, symbol, "15.00");
        assertMoney(get("/api/v1/assets/" + symbol, user, 200).get("price"), "15.00");

        put("/api/v1/assets/" + symbol + "/price", admin, Map.of("price", BigDecimal.ZERO), 400);
        get("/api/v1/assets/DOESNOTEXIST", user, 404);
        post("/api/v1/assets", admin, Map.of("symbol", "bad symbol!", "name", "x", "price", BigDecimal.ONE), 400);
    }

    @Test
    void theFullInvestmentJourney() throws Exception {
        String admin = adminToken();
        String token = registerAndLogin(uniqueEmail());
        String symbol = uniqueSymbol();
        createAsset(admin, symbol, "35.00");
        long accountId = createAccount(token);
        deposit(token, accountId, "10000.00");
        String portfolioUrl = "/api/v1/accounts/" + accountId + "/portfolio";

        // Buy 10 at 35.00 -> 350.00 leaves the cash
        JsonNode firstBuy = order(token, accountId, symbol.toLowerCase(), "BUY", 10, 201);
        assertMoney(firstBuy.get("total"), "350.00");
        assertMoney(firstBuy.get("balanceAfter"), "9650.00");

        JsonNode portfolio = get(portfolioUrl, token, 200);
        JsonNode position = portfolio.get("positions").get(0);
        assertThat(position.get("symbol").asText()).isEqualTo(symbol);
        assertThat(position.get("quantity").asInt()).isEqualTo(10);
        assertMoney(position.get("averagePrice"), "35.00");
        assertMoney(position.get("profitLoss"), "0.00");

        // The price rises to 40.00: unrealized profit of 10 x 5.00
        setPrice(admin, symbol, "40.00");
        portfolio = get(portfolioUrl, token, 200);
        assertMoney(portfolio.get("positions").get(0).get("marketValue"), "400.00");
        assertMoney(portfolio.get("positions").get(0).get("profitLoss"), "50.00");
        assertMoney(portfolio.get("positions").get(0).get("profitLossPercent"), "14.29");
        assertMoney(portfolio.get("totalEquity"), "10050.00"); // 9650.00 cash + 400.00 in shares

        // Buy 10 more at 40.00: the average becomes (350 + 400) / 20 = 37.50
        order(token, accountId, symbol, "BUY", 10, 201);
        portfolio = get(portfolioUrl, token, 200);
        assertThat(portfolio.get("positions").get(0).get("quantity").asInt()).isEqualTo(20);
        assertMoney(portfolio.get("positions").get(0).get("averagePrice"), "37.50");
        assertMoney(portfolio.get("cashBalance"), "9250.00");

        // Sell 5 at 45.00: receives 225.00; realized profit = 225.00 - 5 x 37.50 = 37.50
        setPrice(admin, symbol, "45.00");
        JsonNode sale = order(token, accountId, symbol, "SELL", 5, 201);
        assertMoney(sale.get("total"), "225.00");
        assertMoney(sale.get("realizedProfit"), "37.50");
        assertMoney(sale.get("balanceAfter"), "9475.00");

        // Rules
        assertThat(order(token, accountId, symbol, "SELL", 100, 422).get("code").asText()).isEqualTo("INSUFFICIENT_POSITION");
        assertThat(order(token, accountId, "NOSUCHSYM", "BUY", 1, 404).get("code").asText()).isEqualTo("ASSET_NOT_FOUND");
        assertThat(order(token, accountId, symbol, "BUY", 1_000_000, 422).get("code").asText()).isEqualTo("INSUFFICIENT_FUNDS");
        post("/api/v1/accounts/" + accountId + "/orders", token,
                Map.of("symbol", symbol, "type", "HOLD", "quantity", 1), 400); // not BUY or SELL
        order(token, accountId, symbol, "BUY", 0, 400); // quantity must be at least 1

        // Sell the rest: the position disappears and the cash is credited
        JsonNode lastSale = order(token, accountId, symbol, "SELL", 15, 201);
        assertMoney(lastSale.get("realizedProfit"), "112.50"); // 675.00 - 15 x 37.50
        portfolio = get(portfolioUrl, token, 200);
        assertThat(portfolio.get("positions").size()).isEqualTo(0);
        assertMoney(portfolio.get("cashBalance"), "10150.00");
        assertMoney(portfolio.get("totalEquity"), "10150.00");

        // The statement recorded every movement: 1 deposit, 2 buys and 2 sells
        JsonNode statement = get("/api/v1/accounts/" + accountId + "/transactions?size=100", token, 200);
        assertThat(statement.get("totalElements").asInt()).isEqualTo(5);
        assertThat(get("/api/v1/accounts/" + accountId + "/transactions?type=BUY", token, 200).get("totalElements").asInt()).isEqualTo(2);
        assertThat(get("/api/v1/accounts/" + accountId + "/transactions?type=SELL", token, 200).get("totalElements").asInt()).isEqualTo(2);
    }

    @Test
    void unknownRoutesAndBadBodiesUseTheSameErrorShape() throws Exception {
        String token = registerAndLogin(uniqueEmail());

        get("/api/v1/nothing-here", token, 404);

        JsonNode malformed = call(MockMvcRequestBuilders.post("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON).content("{ this is not json"), token, null, 400);
        assertThat(malformed.get("code").asText()).isEqualTo("MALFORMED_REQUEST");
    }
}
