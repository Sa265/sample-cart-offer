package com.springboot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.springboot.controller.ApplyOfferRequest;
import com.springboot.controller.OfferRequest;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RunWith(SpringRunner.class)
@SpringBootTest
public class CartOfferApplicationTests {

    private static final String APP_BASE_URL = "http://localhost:9001";
    private static final String MOCK_BASE_URL = "http://localhost:1080";
    private final ObjectMapper mapper = new ObjectMapper();

    // ======================== HELPER METHODS ========================

    @Before
    public void setUp() throws Exception {
        resetMockServer();
        mockUserSegment(1, "p1");
        mockUserSegment(2, "p2");
        mockUserSegment(3, "p3");
    }

    public boolean addOffer(int restaurant_id, String offer_type, int offer_value, List<String> segments) throws Exception {
        String urlString = APP_BASE_URL + "/api/v1/offer";
        URL url = new URL(urlString);
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setDoOutput(true);
        con.setRequestMethod("POST");
        con.setRequestProperty("Content-Type", "application/json");

        OfferRequest offerRequest = new OfferRequest(restaurant_id, offer_type, offer_value, segments);
        String jsonBody = mapper.writeValueAsString(offerRequest);

        OutputStream os = con.getOutputStream();
        os.write(jsonBody.getBytes());
        os.flush();
        os.close();

        int responseCode = con.getResponseCode();
        if (responseCode == HttpURLConnection.HTTP_OK) {
            BufferedReader in = new BufferedReader(new InputStreamReader(con.getInputStream()));
            String inputLine;
            StringBuilder response = new StringBuilder();
            while ((inputLine = in.readLine()) != null) {
                response.append(inputLine);
            }
            in.close();
            System.out.println("addOffer response: " + response.toString());
        }
        return responseCode == HttpURLConnection.HTTP_OK;
    }

    public int applyOffer(int cart_value, int user_id, int restaurant_id) throws Exception {
        String urlString = APP_BASE_URL + "/api/v1/cart/apply_offer";
        URL url = new URL(urlString);
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setDoOutput(true);
        con.setRequestMethod("POST");
        con.setRequestProperty("Content-Type", "application/json");

        ApplyOfferRequest request = new ApplyOfferRequest();
        request.setCart_value(cart_value);
        request.setUser_id(user_id);
        request.setRestaurant_id(restaurant_id);

        String jsonBody = mapper.writeValueAsString(request);

        OutputStream os = con.getOutputStream();
        os.write(jsonBody.getBytes());
        os.flush();
        os.close();

        int responseCode = con.getResponseCode();
        Assert.assertEquals("Apply offer should return HTTP 200", HttpURLConnection.HTTP_OK, responseCode);

        InputStream responseStream = con.getInputStream();
        JsonNode responseJson = mapper.readTree(responseStream);
        responseStream.close();

        int cartValue = responseJson.get("cart_value").asInt();
        System.out.println("applyOffer response: cart_value=" + cartValue);
        return cartValue;
    }

    public void mockUserSegment(int user_id, String segment) throws Exception {
        String urlString = MOCK_BASE_URL + "/mockserver/expectation";
        URL url = new URL(urlString);
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setDoOutput(true);
        con.setRequestMethod("PUT");
        con.setRequestProperty("Content-Type", "application/json");

        String expectation = "{"
                + "\"httpRequest\": {"
                + "  \"method\": \"GET\","
                + "  \"path\": \"/api/v1/user_segment\","
                + "  \"queryStringParameters\": {"
                + "    \"user_id\": [\"" + user_id + "\"]"
                + "  }"
                + "},"
                + "\"httpResponse\": {"
                + "  \"statusCode\": 200,"
                + "  \"body\": \"{\\\"segment\\\": \\\"" + segment + "\\\"}\""
                + "}"
                + "}";

        OutputStream os = con.getOutputStream();
        os.write(expectation.getBytes());
        os.flush();
        os.close();

        int responseCode = con.getResponseCode();
        System.out.println("mockUserSegment(user_id=" + user_id + ", segment=" + segment + ") -> " + responseCode);
    }

    public void resetMockServer() throws Exception {
        String urlString = MOCK_BASE_URL + "/mockserver/reset";
        URL url = new URL(urlString);
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setRequestMethod("PUT");
        int responseCode = con.getResponseCode();
        System.out.println("resetMockServer -> " + responseCode);
    }

    // ======================== HAPPY PATH TESTS (TC01-TC06) ========================

    @Test
    public void tc01_flatXForP1Segment() throws Exception {
        boolean added = addOffer(101, "FLATX", 10, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(200, 1, 101);
        Assert.assertEquals("FLATX 10 on cart 200 should give 190", 190, result);
    }

    @Test
    public void tc02_flatPercentForP1Segment() throws Exception {
        boolean added = addOffer(102, "FLATPERCENT", 10, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(200, 1, 102);
        Assert.assertEquals("FLATPERCENT 10% on cart 200 should give 180", 180, result);
    }

    @Test
    public void tc03_flatXForP2Segment() throws Exception {
        boolean added = addOffer(103, "FLATX", 25, Arrays.asList("p2"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(300, 2, 103);
        Assert.assertEquals("FLATX 25 on cart 300 for p2 user should give 275", 275, result);
    }

    @Test
    public void tc04_flatPercentForP3Segment() throws Exception {
        boolean added = addOffer(104, "FLATPERCENT", 15, Arrays.asList("p3"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(400, 3, 104);
        Assert.assertEquals("FLATPERCENT 15% on cart 400 for p3 user should give 340", 340, result);
    }

    @Test
    public void tc05_multiSegmentOfferUserInP1() throws Exception {
        boolean added = addOffer(105, "FLATX", 30, Arrays.asList("p1", "p2"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(250, 1, 105);
        Assert.assertEquals("Multi-segment [p1,p2] FLATX 30 on cart 250 for p1 user should give 220", 220, result);
    }

    @Test
    public void tc06_multiSegmentOfferUserInP2() throws Exception {
        boolean added = addOffer(106, "FLATPERCENT", 20, Arrays.asList("p1", "p2"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(250, 2, 106);
        Assert.assertEquals("Multi-segment [p1,p2] FLATPERCENT 20% on cart 250 for p2 user should give 200", 200, result);
    }

    // ======================== SEGMENT MISMATCH TESTS (TC07-TC09) ========================

    @Test
    public void tc07_segmentMismatchNoDiscount() throws Exception {
        boolean added = addOffer(107, "FLATX", 10, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(200, 3, 107);
        Assert.assertEquals("User p3 with offer for p1 only should get no discount, cart=200", 200, result);
    }

    @Test
    public void tc08_noOfferForRestaurant() throws Exception {
        // No offer added for restaurant 108
        int result = applyOffer(200, 1, 108);
        Assert.assertEquals("No offer for restaurant should return original cart value 200", 200, result);
    }

    @Test
    public void tc09_emptySegmentListInOffer() throws Exception {
        boolean added = addOffer(109, "FLATX", 10, Collections.emptyList());
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(200, 1, 109);
        Assert.assertEquals("Empty segment list should match no user, cart=200", 200, result);
    }

    // ======================== BOUNDARY/EDGE CASES (TC10-TC14) ========================

    @Test
    public void tc10_flatXExceedsCartValueGoesNegative() throws Exception {
        boolean added = addOffer(110, "FLATX", 100, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(50, 1, 110);
        Assert.assertEquals("FLATX 100 on cart 50 should go negative: -50", -50, result);
    }

    @Test
    public void tc11_flatXEqualsCartValueGivesZero() throws Exception {
        boolean added = addOffer(111, "FLATX", 100, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(100, 1, 111);
        Assert.assertEquals("FLATX 100 on cart 100 should give 0", 0, result);
    }

    @Test
    public void tc12_flatPercent100GivesZero() throws Exception {
        boolean added = addOffer(112, "FLATPERCENT", 100, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(150, 1, 112);
        Assert.assertEquals("FLATPERCENT 100% on cart 150 should give 0", 0, result);
    }

    @Test
    public void tc13_largeCartValue() throws Exception {
        boolean added = addOffer(115, "FLATPERCENT", 5, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(999999, 1, 115);
        // (int)(999999 - 999999 * 5 * 0.01) = (int)(949999.05) = 949999
        Assert.assertEquals("FLATPERCENT 5% on cart 999999 should give 949999", 949999, result);
    }

    @Test
    public void tc14_percentageTruncationCheck() throws Exception {
        boolean added = addOffer(116, "FLATPERCENT", 33, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added successfully", added);

        int result = applyOffer(105, 1, 116);
        // (int)(105 - 105 * 33 * 0.01) = (int)(70.35) = 70
        Assert.assertEquals("FLATPERCENT 33% on cart 105 should truncate to 70", 70, result);
    }

    // ======================== MULTIPLE OFFERS TESTS (TC15-TC19) ========================

    @Test
    public void tc15_twoOffersSameRestaurantDifferentSegments() throws Exception {
        boolean added1 = addOffer(117, "FLATX", 20, Arrays.asList("p1"));
        Assert.assertTrue("First offer should be added", added1);
        boolean added2 = addOffer(117, "FLATX", 30, Arrays.asList("p2"));
        Assert.assertTrue("Second offer should be added", added2);

        int result = applyOffer(200, 2, 117);
        Assert.assertEquals("User p2 should get p2 offer: 200-30=170", 170, result);
    }

    @Test
    public void tc16_twoOffersDifferentRestaurants() throws Exception {
        boolean added1 = addOffer(118, "FLATX", 20, Arrays.asList("p1"));
        Assert.assertTrue("Offer for restaurant 118 should be added", added1);
        boolean added2 = addOffer(119, "FLATX", 30, Arrays.asList("p1"));
        Assert.assertTrue("Offer for restaurant 119 should be added", added2);

        int result = applyOffer(200, 1, 119);
        Assert.assertEquals("Restaurant 119 offer should apply: 200-30=170", 170, result);
    }

    @Test
    public void tc17_firstMatchWinsWithFindFirst() throws Exception {
        boolean added1 = addOffer(120, "FLATX", 10, Arrays.asList("p1"));
        Assert.assertTrue("First offer should be added", added1);
        boolean added2 = addOffer(120, "FLATX", 20, Arrays.asList("p1"));
        Assert.assertTrue("Second offer should be added", added2);

        int result = applyOffer(200, 1, 120);
        // findFirst() returns the first matching offer added (FLATX 10)
        Assert.assertEquals("First match wins via findFirst: 200-10=190", 190, result);
    }

    @Test
    public void tc18_threeOffersMatchThirdBySegment() throws Exception {
        boolean added1 = addOffer(121, "FLATX", 10, Arrays.asList("p3"));
        Assert.assertTrue("p3 offer should be added", added1);
        boolean added2 = addOffer(121, "FLATX", 20, Arrays.asList("p2"));
        Assert.assertTrue("p2 offer should be added", added2);
        boolean added3 = addOffer(121, "FLATX", 30, Arrays.asList("p1"));
        Assert.assertTrue("p1 offer should be added", added3);

        int result = applyOffer(200, 1, 121);
        Assert.assertEquals("User p1 matches third offer: 200-30=170", 170, result);
    }

    @Test
    public void tc19_multiSegmentOfferWithThreeSegments() throws Exception {
        boolean added = addOffer(122, "FLATX", 50, Arrays.asList("p3", "p2", "p1"));
        Assert.assertTrue("Offer should be added", added);

        int result = applyOffer(300, 1, 122);
        Assert.assertEquals("User p1 in multi-segment [p3,p2,p1]: 300-50=250", 250, result);
    }

    // ======================== ERROR HANDLING & TYPE VARIATION TESTS (TC20-TC22) ========================

    @Test
    public void tc20_noMockServerExpectationForUser() throws Exception {
        boolean added = addOffer(127, "FLATX", 10, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added", added);

        // user_id=999 has no MockServer expectation -> segment will be null
        int result = applyOffer(200, 999, 127);
        Assert.assertEquals("Unknown user with null segment gets no discount: cart=200", 200, result);
    }

    @Test
    public void tc21_nonFlatXTypePercentage() throws Exception {
        boolean added = addOffer(128, "PERCENTAGE", 10, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added", added);

        int result = applyOffer(200, 1, 128);
        // "PERCENTAGE" != "FLATX" -> treated as percentage: 200 - (int)(200*10*0.01) = 180
        Assert.assertEquals("PERCENTAGE type treated as percent: 200-20=180", 180, result);
    }

    @Test
    public void tc22_caseSensitivityOfOfferType() throws Exception {
        boolean added = addOffer(131, "flatx", 10, Arrays.asList("p1"));
        Assert.assertTrue("Offer should be added", added);

        int result = applyOffer(200, 1, 131);
        // "flatx" != "FLATX" -> treated as percentage: 200 - (int)(200*10*0.01) = 180
        Assert.assertEquals("Lowercase 'flatx' treated as percent: 200-20=180", 180, result);
    }
}
