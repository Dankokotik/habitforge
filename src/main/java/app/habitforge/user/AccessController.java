package app.habitforge.user;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Pages that need no login: sign-in, first run, invitations and new passwords. */
@Controller
class AccessController {

    private final Accounts accounts;
    private final AccessLinks links;
    private final UserRepository users;

    AccessController(Accounts accounts, AccessLinks links, UserRepository users) {
        this.accounts = accounts;
        this.links = links;
        this.users = users;
    }

    @GetMapping("/login")
    String login() {
        return accounts.needsSetup() ? "redirect:/setup" : "login";
    }

    @GetMapping("/setup")
    String setup(@RequestParam(defaultValue = "") String code, Model model) {
        if (!accounts.needsSetup()) {
            return "redirect:/login";
        }
        model.addAttribute("code", code);
        return "setup";
    }

    @PostMapping("/setup")
    String setup(@RequestParam String code, @RequestParam String username, @RequestParam String password,
                 @RequestParam(defaultValue = "") String timeZone, Model model) {
        try {
            accounts.setUp(code, username, password, timeZone);
            return "redirect:/login?ready";
        } catch (Accounts.Rejected e) {
            model.addAttribute("error", e.getMessage()).addAttribute("code", code).addAttribute("username", username);
            return "setup";
        }
    }

    @GetMapping("/join/{token}")
    String join(@PathVariable String token, Model model) {
        describe(token, model);
        return "join";
    }

    @PostMapping("/join/{token}")
    String join(@PathVariable String token, @RequestParam(defaultValue = "") String username,
                @RequestParam String password, @RequestParam(defaultValue = "") String timeZone, Model model) {
        try {
            accounts.join(token, username, password, timeZone);
            return "redirect:/login?ready";
        } catch (Accounts.Rejected e) {
            describe(token, model);
            model.addAttribute("error", e.getMessage()).addAttribute("username", username);
            return "join";
        }
    }

    private void describe(String token, Model model) {
        var link = links.find(token);
        model.addAttribute("valid", link.isPresent());
        model.addAttribute("resetFor", link.map(AccessLinks.Link::userId).flatMap(users::findById)
                .map(AppUser::username).orElse(null));
    }
}
