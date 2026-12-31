package app.habitforge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.habitforge.config.BackupJob;
import app.habitforge.goal.Goal;
import app.habitforge.goal.GoalRepository;
import app.habitforge.habit.HabitHistory;
import app.habitforge.habit.HabitRepository;
import app.habitforge.user.AccessLinks;
import app.habitforge.user.Accounts;
import app.habitforge.user.AppUser;
import app.habitforge.user.UserRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SiteTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("habitforge.data-dir", data::toString);
        registry.add("habitforge.setup-code", () -> "from-the-server");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired Accounts accounts;
    @Autowired AccessLinks links;
    @Autowired UserRepository users;
    @Autowired HabitRepository habits;
    @Autowired GoalRepository goals;
    @Autowired BackupJob backup;

    private final LocalDate today = LocalDate.now(java.time.ZoneId.of("Europe/Kyiv"));

    @BeforeEach
    void clean() {
        jdbc.sql("DELETE FROM app_user").update();
        jdbc.sql("DELETE FROM access_link").update();
    }

    private AppUser person(String name) {
        return users.findById(accounts.create(name, "password-" + name, false, "Europe/Kyiv")).orElseThrow();
    }

    private long habit(AppUser owner) {
        return habits.create(owner.id(), "Читати", "📖", today.minusDays(3), HabitHistory.EVERY_DAY);
    }

    @Test
    void firstAccountNeedsTheCodeFromLogs() throws Exception {
        mvc.perform(get("/login")).andExpect(redirectedUrl("/setup"));
        mvc.perform(post("/setup").with(csrf()).param("code", "wrong").param("username", "dan")
                .param("password", "long-enough")).andExpect(content().string(containsString("Код не підходить")));
        assertThat(users.isEmpty()).isTrue();
        mvc.perform(post("/setup").with(csrf()).param("code", "from-the-server").param("username", "Данило")
                .param("password", "long-enough")).andExpect(redirectedUrl("/login?ready"));
        assertThat(users.findByUsername("данило")).get().extracting(AppUser::admin).isEqualTo(true);
        mvc.perform(get("/setup")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void pagesAreClosedWithoutLogin() throws Exception {
        person("anna");
        for (String page : new String[] {"/", "/stats", "/goals", "/settings", "/habits/new"}) {
            mvc.perform(get(page)).andExpect(status().is3xxRedirection());
        }
    }

    @Test
    void inviteWorksOnceAndGivesOrdinaryAccount() throws Exception {
        String token = links.create(null);
        mvc.perform(post("/join/" + token).with(csrf()).param("username", "olha").param("password", "long-enough"))
                .andExpect(redirectedUrl("/login?ready"));
        assertThat(users.findByUsername("olha")).get().extracting(AppUser::admin).isEqualTo(false);
        mvc.perform(post("/join/" + token).with(csrf()).param("username", "eve").param("password", "long-enough"))
                .andExpect(content().string(containsString("Посилання не діє")));
        assertThat(users.findByUsername("eve")).isEmpty();
    }

    @Test
    void rejectedFormDoesNotBurnTheInvite() throws Exception {
        person("anna");
        String token = links.create(null);
        mvc.perform(post("/join/" + token).with(csrf()).param("username", "anna").param("password", "long-enough"))
                .andExpect(content().string(containsString("вже зайняте")));
        assertThat(links.find(token)).isPresent();
    }

    @Test
    void ordinaryUserCannotManagePeople() throws Exception {
        AppUser anna = person("anna");
        mvc.perform(post("/settings/people/invite").with(user(anna)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/settings").with(user(anna))).andExpect(content().string(not(containsString("Запросити"))));
    }

    @Test
    void checkUpdatesBoardAndIgnoresFuture() throws Exception {
        AppUser anna = person("anna");
        long id = habit(anna);
        mvc.perform(post("/habits/" + id + "/checks").with(user(anna)).with(csrf())
                .param("day", today.toString()).param("done", "true"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("1 день поспіль")));
        mvc.perform(post("/habits/" + id + "/checks").with(user(anna)).with(csrf())
                .param("day", today.plusDays(1).toString()).param("done", "true")).andExpect(status().isOk());
        assertThat(habits.find(anna.id(), id).done()).containsExactly(today);
    }

    @Test
    void peopleCannotTouchEachOthersData() throws Exception {
        AppUser anna = person("anna");
        AppUser eve = person("eve");
        long id = habit(anna);
        goals.create(anna.id(), id, "ціль", Goal.Kind.COUNT, 5, today, null);
        long goal = goals.findAll(anna.id()).getFirst().id();

        mvc.perform(get("/habits/" + id).with(user(eve))).andExpect(status().isNotFound());
        mvc.perform(post("/habits/" + id + "/checks").with(user(eve)).with(csrf())
                .param("day", today.toString()).param("done", "true")).andExpect(status().isNotFound());
        mvc.perform(post("/habits/" + id + "/delete").with(user(eve)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/goals/" + goal + "/delete").with(user(eve)).with(csrf()));
        mvc.perform(post("/goals").with(user(eve)).with(csrf()).param("title", "x").param("kind", "COUNT")
                .param("target", "3").param("habitId", "" + id))
                .andExpect(content().string(containsString("Такої звички немає")));

        assertThat(habits.find(anna.id(), id).done()).isEmpty();
        assertThat(goals.findAll(anna.id())).hasSize(1);
        assertThat(goals.findAll(eve.id())).isEmpty();
    }

    @Test
    void passwordResetEndsOldSessions() throws Exception {
        AppUser anna = person("anna");
        accounts.join(links.create(anna.id()), "", "brand-new-pass", "");
        mvc.perform(get("/").with(user(anna))).andExpect(redirectedUrl("/login"));
    }

    @Test
    void guessingPasswordsIsThrottled() throws Exception {
        person("anna");
        for (int i = 0; i < 6; i++) {
            mvc.perform(post("/login").with(csrf()).param("username", "anna").param("password", "nope"))
                    .andExpect(redirectedUrl("/login?error"));
        }
        mvc.perform(post("/login").with(csrf()).param("username", "Anna").param("password", "password-anna"))
                .andExpect(redirectedUrl("/login?wait"));
    }

    @Test
    void emptyAccountOpensEveryPage() throws Exception {
        AppUser anna = person("anna");
        for (String page : new String[] {"/", "/stats", "/stats?period=month", "/goals", "/settings", "/habits/new"}) {
            mvc.perform(get(page).with(user(anna))).andExpect(status().isOk());
        }
    }

    @Test
    void backupIsACompleteDatabase() throws Exception {
        habit(person("anna"));
        backup.run();
        backup.run();
        try (var files = Files.list(data.resolve("backups"))) {
            Path copy = files.toList().getFirst();
            try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + copy);
                 var rows = c.createStatement().executeQuery("SELECT count(*) FROM habit")) {
                assertThat(rows.getInt(1)).isEqualTo(1);
            }
        }
    }
}
