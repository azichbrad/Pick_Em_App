package com.pickem.app.ui;

import com.pickem.app.model.League;
import com.pickem.app.model.LeagueMember;
import com.pickem.app.model.Player;
import com.pickem.app.repository.LeagueMemberRepository;
import com.pickem.app.repository.LeagueRepository;
import com.pickem.app.repository.PlayerRepository;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.server.VaadinServletRequest;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.theme.lumo.Lumo;
import jakarta.annotation.security.PermitAll;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;

@Route("")
@CssImport("./styles.css")
@PermitAll
public class DashboardView extends VerticalLayout {

    private final PlayerRepository playerRepo;
    private final LeagueMemberRepository leagueMemberRepo;
    private final LeagueRepository leagueRepo; // 1. Added LeagueRepository

    public DashboardView(PlayerRepository playerRepo, LeagueMemberRepository leagueMemberRepo, LeagueRepository leagueRepo) {
        this.playerRepo = playerRepo;
        this.leagueMemberRepo = leagueMemberRepo;
        this.leagueRepo = leagueRepo;

        setWidthFull();
        setMinHeight("100dvh");
        getStyle()
                .set("background-color", "#0b0f19")
                .set("padding-bottom", "32px")
                .set("box-sizing", "border-box");
        setAlignItems(Alignment.CENTER);
        getStyle().set("background-color", "#0b0f19");
        getElement().setAttribute("theme", "dark");

        // 1. Top Header with Logout Button
        HorizontalLayout header = new HorizontalLayout();
        header.setWidthFull();
        header.setJustifyContentMode(JustifyContentMode.END);
        header.setPadding(true);

        Button logoutBtn = new Button("Sign Out", e -> {
            UI.getCurrent().getPage().setLocation("/");
            SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();
            logoutHandler.logout(
                    VaadinServletRequest.getCurrent().getHttpServletRequest(), null, null
            );
        });
        logoutBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        logoutBtn.getStyle().set("color", "#ef4444");
        header.add(logoutBtn);

        // 2. Fetch logged-in user
        String userEmail = "User";
        String userName = "Player";
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (principal instanceof OAuth2User oauth2User) {
            userEmail = oauth2User.getAttribute("email");
            userName = oauth2User.getAttribute("name");
        }

        // 3. Welcome Titles
        VerticalLayout titleLayout = new VerticalLayout();
        titleLayout.setAlignItems(Alignment.CENTER);

        H1 title = new H1("Welcome, " + userName + "!");
        title.getStyle().set("color", "#f8fafc").set("font-size", "1.8rem").set("margin-bottom", "0px");

        Span subtitle = new Span("Select your league to view picks and leaderboards.");
        subtitle.getStyle().set("color", "#94a3b8").set("font-size", "0.95rem");
        titleLayout.add(title, subtitle);

        // 4. Main Container for League Cards
        VerticalLayout leaguesContainer = new VerticalLayout();
        leaguesContainer.setAlignItems(Alignment.CENTER);
        leaguesContainer.setWidthFull();

        // 5. Query Database for User's Leagues (Auto-Provision if missing)
        Player currentPlayer = playerRepo.findByEmail(userEmail).orElse(null);

        if (currentPlayer == null) {
            // This translates to supabase.from('players').insert(...) behind the scenes
            Player newPlayer = new Player();
            newPlayer.setName(userName);
            newPlayer.setEmail(userEmail);
            // newPlayer.setRole("USER"); // Uncomment if your Player model requires a default role

            currentPlayer = playerRepo.save(newPlayer);
        }

        List<LeagueMember> memberships = leagueMemberRepo.findByPlayerId(currentPlayer.getId());

        if (memberships.isEmpty()) {
            Span noLeagues = new Span("You are not in any leagues yet.");
            noLeagues.getStyle().set("color", "#94a3b8").set("margin-top", "20px");
            leaguesContainer.add(noLeagues);
        } else {
            for (LeagueMember membership : memberships) {
                leaguesContainer.add(createLeagueCard(membership.getLeague()));
            }
        }

        // 6. Create/Join League Buttons
        HorizontalLayout actionButtons = new HorizontalLayout();

        Button joinLeagueBtn = new Button("Join League");
        joinLeagueBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        joinLeagueBtn.getStyle().set("color", "#10b981");
        joinLeagueBtn.addClickListener(e -> openJoinLeagueDialog());

        Button createLeagueBtn = new Button("+ Create New League");
        createLeagueBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        createLeagueBtn.getStyle().set("color", "#60a5fa");

        // 2. Wire up the Create League button to open our new dialog
        if (currentPlayer != null) {
            Player finalCurrentPlayer = currentPlayer;
            createLeagueBtn.addClickListener(e -> {
                CreateLeagueDialog dialog = new CreateLeagueDialog(
                        leagueRepo,
                        leagueMemberRepo,
                        playerRepo,
                        finalCurrentPlayer.getId(),
                        () -> UI.getCurrent().getPage().reload() // 3. Refresh the page to show the new card
                );
                dialog.open();
            });
        } else {
            createLeagueBtn.setEnabled(false); // Disable if user isn't in DB
        }

        actionButtons.add(joinLeagueBtn, createLeagueBtn);

        add(header, titleLayout, leaguesContainer, actionButtons);
    }

    private VerticalLayout createLeagueCard(League league) {
        VerticalLayout card = new VerticalLayout();
        card.setSpacing(true);
        card.getStyle()
                .set("background-color", "#151d30")
                .set("border", "1px solid #22304d")
                .set("border-radius", "16px")
                .set("padding", "20px")
                .set("box-shadow", "0 10px 25px -5px rgba(0, 0, 0, 0.3)")
                .set("width", "100%")
                .set("max-width", "420px")
                .set("box-sizing", "border-box");

        H3 leagueTitle = new H3(league.getName());
        leagueTitle.getStyle().set("color", "#f8fafc").set("margin", "0");

        Span leagueDetails = new Span("CFB & NFL Weekly Pick Tracking");
        leagueDetails.getStyle().set("color", "#94a3b8").set("font-size", "0.85rem");

        // 1. Primary Entry Button
        Button enterButton = new Button("Enter League Board", e -> {
            VaadinSession.getCurrent().setAttribute("league_id", league.getId());
            VaadinSession.getCurrent().setAttribute("league_name", league.getName());
            UI.getCurrent().navigate("board");
        });
        enterButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        enterButton.getStyle()
                .set("background-color", "#2563eb")
                .set("flex", "1 1 155px")
                .set("margin", "0")
                .set("max-width", "100%");

        // 2. Leaderboard Button
        Button viewStandingsBtn = new Button("🏆 View Standings", e -> {
            UI.getCurrent().navigate(LeaderboardView.class, league.getId());
        });
        viewStandingsBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        viewStandingsBtn.getStyle()
                .set("flex", "1 1 155px")
                .set("margin", "0")
                .set("max-width", "100%");

        // 3. Responsive Button Row
        HorizontalLayout buttonLayout = new HorizontalLayout(enterButton, viewStandingsBtn);
        buttonLayout.setWidthFull();
        buttonLayout.setSpacing(false);
        buttonLayout.setPadding(false);
        buttonLayout.getStyle()
                .set("flex-wrap", "wrap")
                .set("gap", "10px");

        card.add(leagueTitle, leagueDetails, buttonLayout);
        return card;
    }

    private void openJoinLeagueDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Join a League");
        dialog.getElement().setAttribute("theme", Lumo.DARK);
        dialog.setWidth("380px");
        dialog.setMaxWidth("92vw");

        TextField inputField = new TextField("Invite Link or Code");
        inputField.setPlaceholder("Paste invite link or 6-letter code");
        inputField.setWidthFull();
        inputField.focus();

        Button continueBtn = new Button("Continue", e -> {
            String raw = inputField.getValue() != null ? inputField.getValue().trim() : "";
            if (raw.isEmpty()) {
                inputField.setInvalid(true);
                inputField.setErrorMessage("Please enter an invite link or code");
                return;
            }

            // Accept either a full URL (https://.../join/95HXSZ) or a bare code (95HXSZ)
            if (raw.contains("/join/")) {
                raw = raw.substring(raw.lastIndexOf("/join/") + 6);
            }
            int qIdx = raw.indexOf('?');
            if (qIdx != -1) {
                raw = raw.substring(0, qIdx);
            }
            String cleanCode = raw.replace("/", "").trim().toUpperCase();

            dialog.close();
            UI.getCurrent().navigate(JoinLeagueView.class, cleanCode);
        });
        continueBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        Button cancelBtn = new Button("Cancel", e -> dialog.close());

        dialog.add(inputField);
        dialog.getFooter().add(cancelBtn, continueBtn);
        dialog.open();
    }
}