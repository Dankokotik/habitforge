package app.habitforge.habit;

import app.habitforge.overview.Dashboard;
import app.habitforge.user.AppUser;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class HabitController {

    static final List<String> ICONS = List.of("📖", "💧", "💪", "🏃", "🧘", "😴", "🥗", "🍎", "💊", "🚭",
            "✍️", "🧠", "💻", "🎯", "🎸", "🎨", "🗣️", "💰", "🧹", "🌱", "🐕", "📵", "🙏", "🍵");

    /** Form data. {@code days} holds weekday numbers, 1 = Monday. */
    record Form(String name, String icon, List<Integer> days, LocalDate startDate) {
        int mask() {
            return days == null ? 0 : days.stream().filter(d -> d >= 1 && d <= 7)
                    .mapToInt(d -> HabitHistory.bit(DayOfWeek.of(d))).reduce(0, (a, b) -> a | b);
        }

        String problem(LocalDate today) {
            if (name == null || name.isBlank() || name.strip().length() > 60) {
                return "Дайте звичці назву до 60 символів.";
            }
            if (!ICONS.contains(icon)) {
                return "Оберіть значок зі списку.";
            }
            if (mask() == 0) {
                return "Оберіть хоча б один день тижня.";
            }
            if (startDate == null || startDate.isAfter(today) || startDate.isBefore(today.minusYears(5))) {
                return "Дата початку має бути не пізніше сьогодні й не давніше п'яти років.";
            }
            return null;
        }
    }

    private final HabitRepository habits;
    private final Clock clock;

    HabitController(HabitRepository habits, Clock clock) {
        this.habits = habits;
        this.clock = clock;
    }

    @GetMapping("/habits/new")
    String create(AppUser user, Model model) {
        return form(model, new Form("", ICONS.getFirst(), List.of(1, 2, 3, 4, 5, 6, 7), user.today(clock)),
                null, user, null);
    }

    @PostMapping("/habits")
    String create(AppUser user, @ModelAttribute("form") Form form, Model model) {
        String problem = form.problem(user.today(clock));
        if (problem != null) {
            return form(model, form, null, user, problem);
        }
        habits.create(user.id(), form.name().strip(), form.icon(), form.startDate(), form.mask());
        return "redirect:/";
    }

    @GetMapping("/habits/{id}")
    String edit(AppUser user, @PathVariable long id, Model model) {
        HabitHistory h = habits.find(user.id(), id);
        List<Integer> days = java.util.stream.IntStream.rangeClosed(1, 7)
                .filter(d -> (h.days() & HabitHistory.bit(DayOfWeek.of(d))) != 0).boxed().toList();
        return form(model, new Form(h.habit().name(), h.habit().icon(), days, h.habit().startDate()), h, user, null);
    }

    @PostMapping("/habits/{id}")
    String edit(AppUser user, @PathVariable long id, @ModelAttribute("form") Form form, Model model) {
        HabitHistory h = habits.find(user.id(), id);
        String problem = form.problem(user.today(clock));
        if (problem != null) {
            return form(model, form, h, user, problem);
        }
        habits.update(h, form.name().strip(), form.icon(), form.startDate(), form.mask(), user.today(clock));
        return "redirect:/";
    }

    @PostMapping("/habits/{id}/archive")
    String archive(AppUser user, @PathVariable long id, @RequestParam boolean archived) {
        habits.setArchived(habits.find(user.id(), id), archived, user.today(clock));
        return "redirect:/";
    }

    @PostMapping("/habits/{id}/delete")
    String delete(AppUser user, @PathVariable long id) {
        habits.delete(habits.find(user.id(), id).habit().id());
        return "redirect:/";
    }

    /** Marks a day. Returns the refreshed panel so streaks, windows and calendar change at once. */
    @PostMapping("/habits/{id}/checks")
    String check(AppUser user, @PathVariable long id, @RequestParam LocalDate day, @RequestParam boolean done,
                 @RequestParam(required = false) LocalDate week, Model model) {
        HabitHistory h = habits.find(user.id(), id);
        LocalDate today = user.today(clock);
        if (!day.isAfter(today) && h.isActive(day)) {
            habits.setDone(id, day, done);
        }
        model.addAttribute("board", Dashboard.build(habits.findAll(user.id()), today, week));
        return "dashboard :: board";
    }

    private String form(Model model, Form form, HabitHistory existing, AppUser user, String error) {
        model.addAttribute("user", user).addAttribute("form", form).addAttribute("habit", existing)
                .addAttribute("icons", ICONS).addAttribute("today", user.today(clock)).addAttribute("error", error);
        return "habit";
    }
}
