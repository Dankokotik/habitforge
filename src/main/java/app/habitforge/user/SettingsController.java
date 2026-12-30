package app.habitforge.user;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.ZoneId;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Controller
@RequestMapping("/settings")
class SettingsController {

    private final Accounts accounts;
    private final AccessLinks links;
    private final UserRepository users;

    SettingsController(Accounts accounts, AccessLinks links, UserRepository users) {
        this.accounts = accounts;
        this.links = links;
        this.users = users;
    }

    @GetMapping
    String show(AppUser user, Model model) {
        model.addAttribute("user", user);
        model.addAttribute("zones", ZoneId.getAvailableZoneIds().stream()
                .filter(z -> z.matches("(Africa|America|Asia|Atlantic|Australia|Europe|Indian|Pacific)/.+")
                        || z.equals(user.timeZone().getId())).sorted().toList());
        if (user.admin()) {
            model.addAttribute("people", users.findAll());
        }
        return "settings";
    }

    @PostMapping("/time-zone")
    String timeZone(AppUser user, @RequestParam String timeZone, RedirectAttributes flash) {
        users.updateTimeZone(user.id(), Accounts.zone(timeZone));
        flash.addFlashAttribute("notice", "Часовий пояс збережено.");
        return "redirect:/settings";
    }

    @PostMapping("/password")
    String password(AppUser user, @RequestParam String current, @RequestParam String password,
                    HttpServletRequest request, RedirectAttributes flash) throws ServletException {
        try {
            accounts.changePassword(user, current, password);
        } catch (Accounts.Rejected e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/settings";
        }
        request.logout();
        return "redirect:/login?changed";
    }

    @PostMapping("/people/invite")
    String invite(AppUser user, RedirectAttributes flash) {
        return showLink(null, "Запрошення готове. Надішліть це посилання людині:", flash);
    }

    @PostMapping("/people/{id}/reset")
    String reset(AppUser user, @PathVariable long id, RedirectAttributes flash) {
        return users.findById(id)
                .map(u -> showLink(id, "Посилання для нового пароля, акаунт " + u.username() + ":", flash))
                .orElse("redirect:/settings");
    }

    @PostMapping("/people/{id}/delete")
    String delete(AppUser user, @PathVariable long id, RedirectAttributes flash) {
        if (id != user.id()) {
            users.delete(id);
            flash.addFlashAttribute("notice", "Акаунт і всі його дані видалено.");
        }
        return "redirect:/settings";
    }

    private String showLink(Long userId, String text, RedirectAttributes flash) {
        flash.addFlashAttribute("linkText", text);
        flash.addFlashAttribute("link", ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/join/{token}").build(links.create(userId)).toString());
        return "redirect:/settings#people";
    }
}
