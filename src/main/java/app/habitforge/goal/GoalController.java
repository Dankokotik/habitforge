package app.habitforge.goal;

import app.habitforge.habit.HabitHistory;
import app.habitforge.habit.HabitRepository;
import app.habitforge.user.AppUser;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
class GoalController {

    record Form(String title, Goal.Kind kind, Long habitId, Integer target, LocalDate deadline) {
        String problem(List<HabitHistory> habits, LocalDate today) {
            if (title == null || title.isBlank() || title.strip().length() > 80) {
                return "Дайте цілі назву до 80 символів.";
            }
            if (kind == null || target == null || target < 1 || target > 10_000) {
                return "Вкажіть число від 1 до 10000.";
            }
            if (habitId != null && habits.stream().noneMatch(h -> h.habit().id() == habitId)) {
                return "Такої звички немає.";
            }
            if (kind == Goal.Kind.STREAK && habitId == null) {
                return "Для серії оберіть одну звичку.";
            }
            if (deadline != null && deadline.isBefore(today)) {
                return "Термін уже минув. Оберіть пізнішу дату.";
            }
            return null;
        }
    }

    private final GoalRepository goals;
    private final HabitRepository habits;
    private final Clock clock;

    GoalController(GoalRepository goals, HabitRepository habits, Clock clock) {
        this.goals = goals;
        this.habits = habits;
        this.clock = clock;
    }

    @GetMapping("/goals")
    String list(AppUser user, Model model) {
        return page(user, model, new Form("", Goal.Kind.STREAK, null, 30, null), null);
    }

    @PostMapping("/goals")
    String create(AppUser user, @ModelAttribute("form") Form form, Model model) {
        LocalDate today = user.today(clock);
        String problem = form.problem(habits.findAll(user.id()), today);
        if (problem != null) {
            return page(user, model, form, problem);
        }
        goals.create(user.id(), form.habitId(), form.title().strip(), form.kind(), form.target(), today,
                form.deadline());
        return "redirect:/goals";
    }

    @PostMapping("/goals/{id}/delete")
    String delete(AppUser user, @PathVariable long id) {
        goals.delete(user.id(), id);
        return "redirect:/goals";
    }

    private String page(AppUser user, Model model, Form form, String error) {
        LocalDate today = user.today(clock);
        List<HabitHistory> all = habits.findAll(user.id());
        List<GoalProgress> progress = goals.findAll(user.id()).stream()
                .map(g -> GoalProgress.of(g, all, today))
                .sorted(Comparator.comparing(GoalProgress::achieved)).toList();
        model.addAttribute("user", user).addAttribute("form", form).addAttribute("error", error)
                .addAttribute("today", today)
                .addAttribute("habits", all.stream().map(HabitHistory::habit).filter(h -> !h.archived()).toList())
                .addAttribute("goals", progress);
        return "goals";
    }
}
