package app.habitforge.overview;

import app.habitforge.habit.HabitRepository;
import app.habitforge.user.AppUser;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class OverviewController {

    private final HabitRepository habits;
    private final Clock clock;

    OverviewController(HabitRepository habits, Clock clock) {
        this.habits = habits;
        this.clock = clock;
    }

    @GetMapping("/")
    String dashboard(AppUser user, @RequestParam(required = false) LocalDate week, Model model) {
        model.addAttribute("user", user)
                .addAttribute("board", Dashboard.build(habits.findAll(user.id()), user.today(clock), week));
        return "dashboard";
    }

    @GetMapping("/stats")
    String stats(AppUser user, @RequestParam(defaultValue = "week") String period,
                 @RequestParam(required = false) LocalDate day, Model model) {
        model.addAttribute("user", user).addAttribute("stats",
                Statistics.build(habits.findAll(user.id()), user.today(clock), "month".equals(period), day));
        return "stats";
    }
}
