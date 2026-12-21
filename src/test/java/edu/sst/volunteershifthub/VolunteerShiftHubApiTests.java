package edu.sst.volunteershifthub;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// Not @Transactional: each request must commit and reload, as it does in the running app.
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class VolunteerShiftHubApiTests {

    private static final String PROFILE = """
            {"organizationName":"River Cleanup Collective","email":"river-team@example.test",
             "mission":"Organizes riverside cleanups","causes":["environment"]}""";
    private static final String SECOND_PROFILE = """
            {"organizationName":"Food Bank","email":"food@example.test",
             "mission":"Feeds people","causes":["hunger"]}""";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    int profileId;
    int shiftId;

    @BeforeEach
    void createSample() throws Exception {
        jdbc.update("delete from volunteer_shift_cause_tags");
        jdbc.update("delete from volunteer_shifts");
        jdbc.update("delete from organizer_profile_causes");
        jdbc.update("delete from organizer_profiles");
        profileId = createdId(send(post("/api/profiles"), PROFILE));
        shiftId = createdId(send(post("/api/listings"), shift("[\"cleanup\"]", profileId)));
    }

    @Test
    void walksThroughTheSample() throws Exception {
        mvc.perform(get("/api/profiles/search").param("tag", "ENVironment")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(profileId));
        mvc.perform(get("/api/listings/search").param("tag", "CleanUp")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(shiftId));
        mvc.perform(get("/api/listings/by-owner/" + profileId)).andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":%d,"title":"Riverside sorting shift",
                          "description":"Saturday 09:00 at the east entrance",
                          "causeTags":["cleanup"],"ownerId":%d}]""".formatted(shiftId, profileId),
                        JsonCompareMode.STRICT));
        mvc.perform(get("/api/profiles")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/listings")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void searchMatchesWholeTagsAndReturnsEachRecordOnce() throws Exception {
        send(patch("/api/listings/" + shiftId), "{\"causeTags\":[\"Cleanup\",\"cleanup\",\"river\"]}")
                .andExpect(status().isOk());
        mvc.perform(get("/api/listings/search").param("tag", "cleanup")).andExpect(jsonPath("$", hasSize(1)));
        for (String tag : new String[] {"clean", "%", "none"}) {
            mvc.perform(get("/api/listings/search").param("tag", tag))
                    .andExpect(status().isOk()).andExpect(content().json("[]"));
            mvc.perform(get("/api/profiles/search").param("tag", tag))
                    .andExpect(status().isOk()).andExpect(content().json("[]"));
        }
    }

    @Test
    void putReplacesEverythingButTheId() throws Exception {
        send(put("/api/profiles/" + profileId), """
                {"id":999,"organizationName":"New","email":"NEW@example.test","mission":"M","causes":["b","a"]}""")
                .andExpect(status().isOk());
        mvc.perform(get("/api/profiles/" + profileId)).andExpect(content().json("""
                {"id":%d,"organizationName":"New","email":"new@example.test","mission":"M","causes":["a","b"]}"""
                .formatted(profileId)));

        int second = createdId(send(post("/api/profiles"), SECOND_PROFILE));
        send(put("/api/listings/" + shiftId), """
                {"title":"T","description":"D","causeTags":["x"],"ownerId":%d}""".formatted(second))
                .andExpect(status().isOk());
        mvc.perform(get("/api/listings/" + shiftId)).andExpect(content().json("""
                {"id":%d,"title":"T","description":"D","causeTags":["x"],"ownerId":%d}"""
                .formatted(shiftId, second)));
        mvc.perform(get("/api/listings/by-owner/" + profileId)).andExpect(content().json("[]"));
    }

    @Test
    void putRejectsMissingFields() throws Exception {
        send(put("/api/profiles/" + profileId), "{\"organizationName\":\"Only\"}").andExpect(status().isBadRequest());
        send(put("/api/listings/" + shiftId), "{\"title\":\"Only\"}").andExpect(status().isBadRequest());
    }

    @Test
    void patchChangesOnlySuppliedFieldsAndTreatsNullAsOmitted() throws Exception {
        send(patch("/api/profiles/" + profileId), "{\"mission\":\"Changed\",\"email\":null,\"causes\":null}")
                .andExpect(status().isOk());
        mvc.perform(get("/api/profiles/" + profileId)).andExpect(content().json("""
                {"organizationName":"River Cleanup Collective","email":"river-team@example.test",
                 "mission":"Changed","causes":["environment"]}"""));

        send(patch("/api/listings/" + shiftId), "{\"title\":\"Changed\",\"ownerId\":null}").andExpect(status().isOk());
        mvc.perform(get("/api/listings/" + shiftId)).andExpect(content().json("""
                {"title":"Changed","description":"Saturday 09:00 at the east entrance",
                 "causeTags":["cleanup"],"ownerId":%d}""".formatted(profileId)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"mission\":\" \"}", "{\"email\":\"nope\"}", "{\"causes\":[]}", "{\"causes\":[\"\"]}",
            "{\"causes\":[null]}", "not json"})
    void rejectsInvalidProfilePatch(String body) throws Exception {
        send(patch("/api/profiles/" + profileId), body).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        send(post("/api/profiles"), "{}").andExpect(status().isBadRequest());
        send(post("/api/listings"), "{}").andExpect(status().isBadRequest());
        send(patch("/api/listings/" + shiftId), "{\"title\":\"\"}").andExpect(status().isBadRequest());
        for (String path : new String[] {"/api/profiles/abc", "/api/listings/abc", "/api/profiles/search",
                "/api/listings/search", "/api/profiles/search?tag=", "/api/listings/search?tag="}) {
            mvc.perform(get(path)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void reportsMissingRecordsAndOwners() throws Exception {
        for (String path : new String[] {"/api/profiles/0", "/api/listings/0", "/api/listings/by-owner/0"}) {
            mvc.perform(get(path)).andExpect(status().isNotFound());
        }
        send(put("/api/profiles/0"), PROFILE).andExpect(status().isNotFound());
        send(patch("/api/profiles/0"), "{}").andExpect(status().isNotFound());
        send(put("/api/listings/0"), shift("[\"x\"]", profileId)).andExpect(status().isNotFound());
        send(patch("/api/listings/0"), "{}").andExpect(status().isNotFound());
        send(post("/api/listings"), shift("[\"x\"]", 0)).andExpect(status().isNotFound());
        send(patch("/api/listings/" + shiftId), "{\"ownerId\":0}").andExpect(status().isNotFound());
    }

    @Test
    void rejectsDuplicateEmailIgnoringCaseButAllowsKeepingYourOwn() throws Exception {
        String duplicate = PROFILE.replace("river-team", "RIVER-Team");
        send(post("/api/profiles"), duplicate).andExpect(status().isConflict())
                .andExpect(status().reason(containsString("already in use")));

        int second = createdId(send(post("/api/profiles"), SECOND_PROFILE));
        send(put("/api/profiles/" + second), duplicate).andExpect(status().isConflict());
        send(patch("/api/profiles/" + second), "{\"email\":\"river-team@example.test\"}")
                .andExpect(status().isConflict());
        mvc.perform(get("/api/profiles/" + second)).andExpect(jsonPath("$.email").value("food@example.test"));

        send(put("/api/profiles/" + profileId), duplicate).andExpect(status().isOk());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static int createdId(ResultActions result) throws Exception {
        return JsonPath.read(result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.id");
    }

    private static String shift(String tags, int ownerId) {
        return """
                {"title":"Riverside sorting shift","description":"Saturday 09:00 at the east entrance",
                 "causeTags":%s,"ownerId":%d}""".formatted(tags, ownerId);
    }
}
