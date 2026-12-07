package com.pickem.app.ui;

import com.pickem.app.model.League;
import com.pickem.app.model.LeagueMember;
import com.pickem.app.model.Pick;
import com.pickem.app.model.Player;
import com.pickem.app.model.PlayerRecord;
import com.pickem.app.repository.LeagueMemberRepository;
import com.pickem.app.repository.LeagueRepository;
import com.pickem.app.repository.PickRepository;
import com.pickem.app.repository.PlayerRecordRepository;
import com.pickem.app.repository.PlayerRepository;
import com.pickem.app.service.api.GameSyncService;
import com.pickem.app.service.billing.StripeCheckoutService;
import com.pickem.app.service.game.ConferenceService;
import com.pickem.app.service.game.OddsService;
import com.pickem.app.service.player.ParlayService;
import com.pickem.app.service.player.PickService;
import com.pickem.app.service.game.TeamAtsService;
import com.pickem.app.service.billing.StripeCheckoutService;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.tabs.TabSheetVariant;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.theme.lumo.Lumo;
import jakarta.annotation.security.PermitAll;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.pickem.app.service.game.GameAnalyticsService;

import java.util.List;
import java.util.stream.IntStream;

@Route(value = "board", layout = MainLayout.class)
@CssImport("./styles.css")
@PermitAll
public class BoardView extends VerticalLayout implements BeforeEnterObserver {

    private final PlayerRepository playerRepo;
    private final PickRepository pickRepo;
    private final OddsService oddsService;
    private final ConferenceService conferenceService;
    private final GameSyncService gameSyncService;
    private final PlayerRecordRepository playerRecordRepo;
    private final PickService pickService;
    private final ParlayService parlayService;
    private final LeagueMemberRepository leagueMemberRepo;
    private final LeagueRepository leagueRepo; // 1. Added LeagueRepository
    private final GameAnalyticsService analyticsService;
    private final TeamAtsService teamAtsService;
    private final StripeCheckoutService stripeCheckoutService;

    public BoardView(PlayerRepository playerRepo, PickRepository pickRepo, OddsService oddsService,
                     ConferenceService conferenceService,
                     GameSyncService gameSyncService, PlayerRecordRepository playerRecordRepo,
                     PickService pickService, ParlayService parlayService,
                     LeagueMemberRepository leagueMemberRepo,
                     LeagueRepository leagueRepo, GameAnalyticsService analyticsService, TeamAtsService teamAtsService, StripeCheckoutService stripeCheckoutService) { // Inject it here
        this.playerRepo = playerRepo;
        this.pickRepo = pickRepo;
        this.oddsService = oddsService;
        this.conferenceService = conferenceService;
        this.gameSyncService = gameSyncService;
        this.playerRecordRepo = playerRecordRepo;
        this.parlayService = parlayService;
        this.pickService = pickService;
        this.leagueMemberRepo = leagueMemberRepo;
        this.leagueRepo = leagueRepo;
        this.analyticsService = analyticsService;
        this.teamAtsService = teamAtsService;
        this.stripeCheckoutService = stripeCheckoutService;

        getElement().setAttribute("theme", Lumo.DARK);
        setSizeFull();
        setPadding(true);
        getStyle().set("background-color", "#0b0f19");

        renderTabs();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Long currentLeagueId = (Long) VaadinSession.getCurrent().getAttribute("league_id");
        if (currentLeagueId == null) {
            event.forwardTo(DashboardView.class);
            return;
        }

        List<String> proParam = event.getLocation().getQueryParameters().getParameters().get("pro");
        if (proParam != null && !proParam.isEmpty()) {
            String status = proParam.get(0);
            if ("success".equalsIgnoreCase(status)) {
                Notification toast = Notification.show(
                        "🎉 Payment received! Your PRO Analytics are now unlocked.",
                        6000,
                        Notification.Position.TOP_CENTER
                );
                toast.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
            } else if ("canceled".equalsIgnoreCase(status)) {
                Notification.show(
                        "Checkout canceled — no charge was made.",
                        4000,
                        Notification.Position.TOP_CENTER
                );
            }
        }
    }

    private void renderTabs() {
        removeAll();

        Long currentLeagueId = (Long) VaadinSession.getCurrent().getAttribute("league_id");
        if (currentLeagueId == null) {
            return;
        }

        League activeLeague = leagueRepo.findById(currentLeagueId).orElse(null);
        boolean parlayEnabled = activeLeague != null && Boolean.TRUE.equals(activeLeague.getEnableGroupParlay());

        TabSheet tabSheet = new TabSheet();
        tabSheet.setSizeFull();
        tabSheet.addThemeVariants(TabSheetVariant.LUMO_BORDERED);

        Image collegeLogo = new Image("/images/cfp.png", "College Football Logo");
        collegeLogo.setWidth("20px");
        collegeLogo.setHeight("20px");
        collegeLogo.getStyle().set("margin-right", "8px");

        HorizontalLayout collegeTabLabel = new HorizontalLayout(collegeLogo, new Span("CFB"));
        collegeTabLabel.setAlignItems(Alignment.CENTER);
        collegeTabLabel.setSpacing(false);

        Image nflLogo = new Image("/images/nfl.png", "NFL Logo");
        nflLogo.setWidth("20px");
        nflLogo.setHeight("20px");
        nflLogo.getStyle().set("margin-right", "8px");

        HorizontalLayout nflTabLabel = new HorizontalLayout(nflLogo, new Span("NFL"));
        nflTabLabel.setAlignItems(Alignment.CENTER);
        nflTabLabel.setSpacing(false);

        Button groupParlayBtn = new Button();
        groupParlayBtn.getStyle().set("margin-right", "8px");
        groupParlayBtn.setVisible(parlayEnabled);

        int[] currentWeeks = { calculateCurrentWeek("NCAAF"), calculateCurrentWeek("NFL") };
        String[] currentTab = { "NCAAF" };

        // Fetch league memberships once and reuse for both leagueSize and owner lookup
        List<LeagueMember> memberships = leagueMemberRepo.findByLeagueId(currentLeagueId);
        int leagueSize = memberships.size();

        Runnable updateParlayBtnState = () -> {
            if (!parlayEnabled) {
                return;
            }
            int masterWeek = currentTab[0].equals("NCAAF") ? currentWeeks[0] : (currentWeeks[1] + 1);
            int lockedCount = parlayService.getLockedPickCount(currentLeagueId, masterWeek);
            String slateLabel = getSlateSundayForWeek(masterWeek);

            if (lockedCount >= leagueSize) {
                groupParlayBtn.setText(slateLabel + " (Ready)");
                groupParlayBtn.addThemeVariants(
                        com.vaadin.flow.component.button.ButtonVariant.LUMO_SUCCESS,
                        com.vaadin.flow.component.button.ButtonVariant.LUMO_PRIMARY
                );
            } else {
                groupParlayBtn.setText(slateLabel + " (" + lockedCount + "/" + leagueSize + ")");
                groupParlayBtn.removeThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_SUCCESS);
                groupParlayBtn.addThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_PRIMARY);
            }
        };

        groupParlayBtn.addClickListener(e -> {
            int masterWeek = currentTab[0].equals("NCAAF") ? currentWeeks[0] : (currentWeeks[1] + 1);

            GroupParlayDialog dialog = new GroupParlayDialog(
                    currentLeagueId, masterWeek, parlayService, playerRepo, oddsService,
                    conferenceService, gameSyncService, updateParlayBtnState, leagueMemberRepo
            );
            dialog.open();
        });

        // --- TAB SUFFIX CONTROLS ---
        HorizontalLayout tabRightControls = new HorizontalLayout();
        tabRightControls.setAlignItems(Alignment.CENTER);
        tabRightControls.add(groupParlayBtn);

        if (activeLeague != null && activeLeague.getOwnerId() != null) {
            Long ownerId = activeLeague.getOwnerId();
            Player owner = memberships.stream()
                    .map(LeagueMember::getPlayer)
                    .filter(p -> p != null && ownerId.equals(p.getId()))
                    .findFirst()
                    .orElseGet(() -> playerRepo.findById(ownerId).orElse(null));

            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String currentUser = "";
            String currentEmail = null;
            if (auth != null) {
                if (auth.getPrincipal() instanceof org.springframework.security.oauth2.core.user.OAuth2User oauthUser) {
                    currentEmail = oauthUser.getAttribute("email");
                    currentUser = oauthUser.getAttribute("name");
                    if (currentUser == null) currentUser = oauthUser.getAttribute("given_name");
                }
                if (currentUser == null || currentUser.isEmpty()) {
                    currentUser = auth.getName();
                }
            }
            final String loggedInUserLower = currentUser != null ? currentUser.toLowerCase() : "";

            boolean isOwner = owner != null && (
                    (currentEmail != null && owner.getEmail() != null && owner.getEmail().equalsIgnoreCase(currentEmail))
                            || (!loggedInUserLower.isEmpty() && owner.getName() != null
                            && (loggedInUserLower.contains(owner.getName().toLowerCase()) || owner.getName().toLowerCase().contains(loggedInUserLower)))
            );

            if (isOwner) {
                League finalActiveLeague = activeLeague;

                Button settingsBtn = new Button("⚙️", click -> {
                    LeagueSettingsDialog dialog = new LeagueSettingsDialog(finalActiveLeague, leagueRepo);
                    dialog.open();
                });

                settingsBtn.addThemeVariants(
                        com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY,
                        com.vaadin.flow.component.button.ButtonVariant.LUMO_ICON
                );

                settingsBtn.getStyle()
                        .set("color", "#94a3b8")
                        .set("margin-left", "4px")
                        .set("margin-right", "8px")
                        .set("padding", "0")
                        .set("min-width", "auto");

                tabRightControls.add(settingsBtn);
            }
        }
        tabSheet.setSuffixComponent(tabRightControls);

        // --- TABS (CFB EAGER, NFL LAZY-LOADED ON CLICK) ---
        boolean[] nflLoaded = { false };
        VerticalLayout nflContainer = new VerticalLayout();
        nflContainer.setSizeFull();
        nflContainer.setPadding(false);

        com.vaadin.flow.component.tabs.Tab cfbTab = tabSheet.add(collegeTabLabel, createTabContent("NCAAF", week -> {
            currentWeeks[0] = week;
            if (currentTab[0].equals("NCAAF")) updateParlayBtnState.run();
        }));

        com.vaadin.flow.component.tabs.Tab nflTab = tabSheet.add(nflTabLabel, nflContainer);

        tabSheet.addSelectedChangeListener(event -> {
            boolean isCfb = event.getSelectedTab().equals(cfbTab);
            currentTab[0] = isCfb ? "NCAAF" : "NFL";

            if (!isCfb && !nflLoaded[0]) {
                nflLoaded[0] = true;
                nflContainer.add(createTabContent("NFL", week -> {
                    currentWeeks[1] = week;
                    if (currentTab[0].equals("NFL")) updateParlayBtnState.run();
                }));
            }
            updateParlayBtnState.run();
        });

        updateParlayBtnState.run();
        add(tabSheet);
    }

    private VerticalLayout createTabContent(String sport, java.util.function.Consumer<Integer> onWeekChanged) {
        VerticalLayout container = new VerticalLayout();
        container.setSizeFull();
        container.setPadding(false);

        HorizontalLayout controls = new HorizontalLayout();
        controls.setWidthFull();
        controls.setJustifyContentMode(JustifyContentMode.BETWEEN);
        controls.setAlignItems(Alignment.END);
        controls.getStyle().set("flex-wrap", "wrap").set("gap", "8px");

        int minWeek = sport.equals("NCAAF") ? 0 : 1;
        int maxWeek = sport.equals("NCAAF") ? 19 : 18;

        ComboBox<Integer> weekSelector = new ComboBox<>("Week");
        weekSelector.setItems(IntStream.rangeClosed(minWeek, maxWeek).boxed().toList());
        weekSelector.setItemLabelGenerator(week -> formatWeekLabel(sport, week));
        weekSelector.setValue(calculateCurrentWeek(sport));
        weekSelector.setWidth("220px");

        Button prevButton = new Button(com.vaadin.flow.component.icon.VaadinIcon.ANGLE_LEFT.create());
        prevButton.addThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_ICON, com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY);
        prevButton.addClickListener(e -> {
            Integer current = weekSelector.getValue();
            if (current != null && current > minWeek) {
                weekSelector.setValue(current - 1);
            }
        });

        Button nextButton = new Button(com.vaadin.flow.component.icon.VaadinIcon.ANGLE_RIGHT.create());
        nextButton.addThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_ICON, com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY);
        nextButton.addClickListener(e -> {
            Integer current = weekSelector.getValue();
            if (current != null && current < maxWeek) {
                weekSelector.setValue(current + 1);
            }
        });

        VerticalLayout boardGrid = new VerticalLayout();
        boardGrid.setSizeFull();
        boardGrid.setPadding(false);

        HorizontalLayout leftControls = new HorizontalLayout(prevButton, weekSelector, nextButton);
        leftControls.setAlignItems(Alignment.END);

        String statsLabel = "NCAAF".equalsIgnoreCase(sport) ? "📊 CFB Stats" : "📊 NFL Stats";
        Button analyticsBtn = new Button(statsLabel, e -> {
            Integer selectedWeek = weekSelector.getValue();
            boolean isPremium = isCurrentUserPremium();
            List<com.pickem.app.model.Game> weeklyGames =
                    gameSyncService.getGamesForSportAndWeekFromDb(sport, selectedWeek);

            Long activeLeagueId = (Long) VaadinSession.getCurrent().getAttribute("league_id");
            League activeLeague = activeLeagueId != null ? leagueRepo.findById(activeLeagueId).orElse(null) : null;

            // --- UPDATED LINES ---
            int basePicksPerWeek = (activeLeague != null && activeLeague.getPicksPerWeek() != null)
                    ? activeLeague.getPicksPerWeek() : 5;
            int picksPerWeek = getEffectivePicksPerWeek(sport, selectedWeek, basePicksPerWeek);
            // ---------------------

            Player currentPlayer = findCurrentPlayer();
            String currentEmail = getCurrentUserEmail(currentPlayer);
            boolean isLeagueAdmin = activeLeague != null
                    && activeLeague.getOwnerId() != null
                    && currentPlayer != null
                    && activeLeague.getOwnerId().equals(currentPlayer.getId());
            boolean weekLocked = isWeekLocked(sport, selectedWeek);

            AnalyticsDialog dialog = new AnalyticsDialog(
                    sport,
                    selectedWeek,
                    formatWeekLabel(sport, selectedWeek),
                    isPremium,
                    weeklyGames,
                    analyticsService,
                    teamAtsService,
                    stripeCheckoutService,
                    pickService,
                    pickRepo,
                    activeLeagueId,
                    currentPlayer,
                    currentEmail,
                    picksPerWeek,
                    weekLocked,
                    isLeagueAdmin,
                    () -> renderPlayerColumns(boardGrid, sport, selectedWeek)
            );
            dialog.open();
        });
        analyticsBtn.getStyle()
                .set("background", "rgba(56, 189, 248, 0.14)")
                .set("color", "#38bdf8")
                .set("border", "1px solid rgba(56, 189, 248, 0.35)")
                .set("border-radius", "9999px")
                .set("font-weight", "600")
                .set("cursor", "pointer");

        controls.add(leftControls, analyticsBtn);

        prevButton.setEnabled(weekSelector.getValue() > minWeek);
        nextButton.setEnabled(weekSelector.getValue() < maxWeek);

        renderPlayerColumns(boardGrid, sport, weekSelector.getValue());

        weekSelector.addValueChangeListener(event -> {
            Integer val = event.getValue();
            if (val != null) {
                prevButton.setEnabled(val > minWeek);
                nextButton.setEnabled(val < maxWeek);
                renderPlayerColumns(boardGrid, sport, val);
                onWeekChanged.accept(val);
            }
        });

        container.add(controls, boardGrid);
        return container;
    }

    private void renderPlayerColumns(VerticalLayout boardGrid, String sport, Integer selectedWeek) {
        long startTime = System.currentTimeMillis();
        boardGrid.removeAll();

        Long leagueId = (Long) VaadinSession.getCurrent().getAttribute("league_id");

        // Prevent Spring Data crash if session is missing; beforeEnter will handle the redirect
        if (leagueId == null) {
            return;
        }

        long t0 = System.currentTimeMillis();
        List<LeagueMember> memberships = leagueMemberRepo.findByLeagueId(leagueId);
        long t1 = System.currentTimeMillis();

        List<Player> activeLeaguePlayers = new java.util.ArrayList<>(
                memberships.stream()
                        .map(LeagueMember::getPlayer)
                        .toList()
        );

        League activeLeague = leagueRepo.findById(leagueId).orElse(null);
        long t2 = System.currentTimeMillis();
        int basePicksPerWeek = activeLeague != null && activeLeague.getPicksPerWeek() != null ? activeLeague.getPicksPerWeek() : 5;
        int picksPerWeek = getEffectivePicksPerWeek(sport, selectedWeek, basePicksPerWeek);

        List<PlayerRecord> allWeeklyRecords = playerRecordRepo.findByLeagueIdAndSport(leagueId, sport).stream()
                .filter(r -> r.getWeekNumber() != null && r.getWeekNumber() < 90)
                .toList();
        long t3 = System.currentTimeMillis();

        java.util.Map<Long, int[]> aggregatedMap = new java.util.HashMap<>();
        for (Player p : activeLeaguePlayers) {
            aggregatedMap.put(p.getId(), new int[3]);
        }

        for (PlayerRecord rec : allWeeklyRecords) {
            if (rec.getPlayer() != null && aggregatedMap.containsKey(rec.getPlayer().getId())) {
                int[] stats = aggregatedMap.get(rec.getPlayer().getId());
                stats[0] += rec.getWins();
                stats[1] += rec.getLosses();
                stats[2] += rec.getPushes();
            }
        }

        java.util.Map<Long, Player> playerMap = activeLeaguePlayers.stream()
                .collect(java.util.stream.Collectors.toMap(Player::getId, p -> p));

        List<PlayerRecord> overallRecords = aggregatedMap.entrySet().stream()
                .map(entry -> {
                    PlayerRecord total = new PlayerRecord(playerMap.get(entry.getKey()), sport, 99, leagueId);
                    total.setWins(entry.getValue()[0]);
                    total.setLosses(entry.getValue()[1]);
                    total.setPushes(entry.getValue()[2]);
                    return total;
                })
                .sorted((a, b) -> {
                    if (b.getWins() != a.getWins()) {
                        return Integer.compare(b.getWins(), a.getWins());
                    }
                    return Integer.compare(a.getLosses(), b.getLosses());
                })
                .toList();

        // Filter the already-fetched records in memory instead of running a second DB query
        java.util.Map<Long, PlayerRecord> weeklyRecordMap = allWeeklyRecords.stream()
                .filter(r -> selectedWeek.equals(r.getWeekNumber())
                        && r.getPlayer() != null
                        && aggregatedMap.containsKey(r.getPlayer().getId()))
                .collect(java.util.stream.Collectors.toMap(
                        r -> r.getPlayer().getId(),
                        r -> r,
                        (r1, r2) -> r1
                ));

        List<Pick> weeklyPicList = pickRepo.findByLeagueIdAndWeekNumberAndSport(leagueId, selectedWeek, sport);
        long t4 = System.currentTimeMillis();

        java.util.Map<Long, java.util.Map<Integer, Pick>> playerPicksMap = weeklyPicList.stream()
                .filter(p -> aggregatedMap.containsKey(p.getPlayer().getId()))
                .collect(java.util.stream.Collectors.groupingBy(
                        p -> p.getPlayer().getId(),
                        java.util.stream.Collectors.toMap(Pick::getSlotNumber, p -> p, (p1, p2) -> p1)
                ));

        List<com.pickem.app.model.Game> weeklyGames = gameSyncService.getGamesForSportAndWeekFromDb(sport, selectedWeek);
        long t5 = System.currentTimeMillis();

        java.util.Map<String, com.pickem.app.model.Game> gamesMap = weeklyGames == null ? java.util.Map.of() :
                weeklyGames.stream().collect(java.util.stream.Collectors.toMap(com.pickem.app.model.Game::getId, g -> g));

        java.time.Instant liveCutoff = java.time.Instant.now();

        HorizontalLayout leaderboardBar = new HorizontalLayout();
        leaderboardBar.setWidthFull();
        leaderboardBar.getStyle()
                .set("flex-wrap", "nowrap")
                .set("overflow-x", "auto")
                .set("gap", "16px")
                .set("padding-bottom", "8px")
                .set("-webkit-overflow-scrolling", "touch")
                .set("align-items", "baseline")
                .set("flex-shrink", "0")
                .set("min-height", "45px");
        leaderboardBar.setAlignItems(Alignment.CENTER);

        Span leaderboardTitle = new Span("🏆 " + sport + " Overall Leaderboard: ");
        leaderboardTitle.getStyle()
                .set("font-weight", "bold")
                .set("color", "#38bdf8")
                .set("white-space", "nowrap");
        leaderboardBar.add(leaderboardTitle);

        for (PlayerRecord rec : overallRecords) {
            Span statSpan = new Span(rec.getPlayer().getName() + ": " + rec.getWins() + "W-" + rec.getLosses() + "L-" + rec.getPushes() + "P");
            statSpan.getStyle().set("white-space", "nowrap");
            leaderboardBar.add(statSpan);
        }
        boardGrid.add(leaderboardBar);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String currentUser = "";
        String authEmail = null;

        if (auth != null) {
            if (auth.getPrincipal() instanceof org.springframework.security.oauth2.core.user.OAuth2User oauthUser) {
                authEmail = oauthUser.getAttribute("email");
                currentUser = oauthUser.getAttribute("name");
                if (currentUser == null) currentUser = oauthUser.getAttribute("given_name");
            }
            if (currentUser == null || currentUser.isEmpty()) {
                currentUser = auth.getName();
            }
        }

        final String loggedInUserLower = currentUser != null ? currentUser.toLowerCase() : "";
        final String loggedInEmail = authEmail;

        // Resolve logged-in player ONCE in memory (no DB query inside the slot loop)
        Player loggedInPlayer = activeLeaguePlayers.stream()
                .filter(p -> (loggedInEmail != null && p.getEmail() != null && p.getEmail().equalsIgnoreCase(loggedInEmail))
                        || (!loggedInUserLower.isEmpty() && p.getName() != null
                        && (loggedInUserLower.contains(p.getName().toLowerCase())
                        || p.getName().toLowerCase().contains(loggedInUserLower))))
                .findFirst()
                .orElse(null);

        // Check if current user is the league commissioner (check in-memory playerMap first)
        boolean isLeagueAdmin = false;
        if (activeLeague != null && activeLeague.getOwnerId() != null) {
            Player owner = playerMap.get(activeLeague.getOwnerId());
            if (owner == null) {
                owner = playerRepo.findById(activeLeague.getOwnerId()).orElse(null);
            }
            if (owner != null) {
                isLeagueAdmin = (loggedInEmail != null && owner.getEmail() != null && owner.getEmail().equalsIgnoreCase(loggedInEmail))
                        || (!loggedInUserLower.isEmpty() && owner.getName() != null
                        && (loggedInUserLower.contains(owner.getName().toLowerCase())
                        || owner.getName().toLowerCase().contains(loggedInUserLower)));
            }
        }

        activeLeaguePlayers.sort((p1, p2) -> {
            String p1Name = p1.getName().toLowerCase();
            String p2Name = p2.getName().toLowerCase();

            boolean isP1Current = (loggedInPlayer != null && loggedInPlayer.getId().equals(p1.getId()))
                    || (!loggedInUserLower.isEmpty() && (loggedInUserLower.contains(p1Name) || p1Name.contains(loggedInUserLower)));
            boolean isP2Current = (loggedInPlayer != null && loggedInPlayer.getId().equals(p2.getId()))
                    || (!loggedInUserLower.isEmpty() && (loggedInUserLower.contains(p2Name) || p2Name.contains(loggedInUserLower)));

            if (isP1Current && !isP2Current) return -1;
            if (!isP1Current && isP2Current) return 1;

            PlayerRecord r1 = weeklyRecordMap.getOrDefault(p1.getId(), new PlayerRecord(p1, sport, selectedWeek, leagueId));
            PlayerRecord r2 = weeklyRecordMap.getOrDefault(p2.getId(), new PlayerRecord(p2, sport, selectedWeek, leagueId));

            if (r2.getWins() != r1.getWins()) {
                return Integer.compare(r2.getWins(), r1.getWins());
            }
            return Integer.compare(r1.getLosses(), r2.getLosses());
        });

        long uiLoopStart = System.currentTimeMillis();
        boolean weekLocked = isWeekLocked(sport, selectedWeek);

        for (Player player : activeLeaguePlayers) {
            VerticalLayout playerCard = new VerticalLayout();
            playerCard.setPadding(true);
            playerCard.setSpacing(true);

            playerCard.getStyle()
                    .set("background-color", "#151d30")
                    .set("border", "1px solid #22304d")
                    .set("border-radius", "16px")
                    .set("box-shadow", "0 10px 25px -5px rgba(0, 0, 0, 0.3)")
                    .set("margin-bottom", "15px");

            HorizontalLayout playerHeader = new HorizontalLayout();
            playerHeader.setWidthFull();
            playerHeader.setJustifyContentMode(JustifyContentMode.BETWEEN);
            playerHeader.setAlignItems(Alignment.CENTER);

            H2 name = new H2(player.getName());
            name.getStyle().set("margin", "0").set("font-size", "1.25rem").set("font-weight", "700");

            PlayerRecord currentWeekRec = weeklyRecordMap.getOrDefault(player.getId(), new PlayerRecord(player, sport, selectedWeek, leagueId));
            Span recordBadge = new Span(currentWeekRec.getWins() + "W - " + currentWeekRec.getLosses() + "L - " + currentWeekRec.getPushes() + "P");
            recordBadge.getStyle()
                    .set("background", "rgba(59, 130, 246, 0.15)")
                    .set("color", "#60a5fa")
                    .set("font-size", "0.75rem")
                    .set("font-weight", "600")
                    .set("padding", "4px 8px")
                    .set("border-radius", "9999px")
                    .set("border", "1px solid rgba(59, 130, 246, 0.3)");

            playerHeader.add(name, recordBadge);
            playerCard.add(playerHeader);

            java.util.Map<Integer, Pick> slotPickMap = playerPicksMap.getOrDefault(player.getId(), java.util.Map.of());

            boolean isOwnPick = (loggedInPlayer != null && loggedInPlayer.getId().equals(player.getId()))
                    || (!loggedInUserLower.isEmpty() && player.getName() != null
                    && (loggedInUserLower.contains(player.getName().toLowerCase())
                    || player.getName().toLowerCase().contains(loggedInUserLower)));

            for (int slot = 1; slot <= picksPerWeek; slot++) {
                int currentSlot = slot;
                Pick existingPick = slotPickMap.get(currentSlot);

                boolean gameLocked = false;
                if (existingPick != null && existingPick.getGameId() != null) {
                    com.pickem.app.model.Game game = gamesMap.get(existingPick.getGameId());
                    if (game != null && game.getCommenceTime() != null) {
                        gameLocked = game.getCommenceTime().isBefore(liveCutoff);
                    }
                }

                Button slotButton = new Button();
                slotButton.setWidthFull();
                slotButton.setHeight("50px");

                if (existingPick != null) {
                    com.vaadin.flow.component.html.Div slotContent = new com.vaadin.flow.component.html.Div();
                    slotContent.addClassName("pick-card-wrapper");

                    com.vaadin.flow.component.html.Div topRow = new com.vaadin.flow.component.html.Div();
                    topRow.getStyle().set("display", "flex");
                    topRow.getStyle().set("align-items", "center");
                    topRow.getStyle().set("gap", "8px");

                    if (existingPick.getLogoUrl() != null && !existingPick.getLogoUrl().isEmpty()) {
                        if (existingPick.getLogoUrl().contains("|")) {
                            String[] urls = existingPick.getLogoUrl().split("\\|");
                            Image awayLogo = new Image(urls[0], "away logo");
                            awayLogo.setWidth("20px");
                            awayLogo.setHeight("20px");
                            awayLogo.getStyle().set("flex-shrink", "0").set("margin-right", "2px");

                            Image homeLogo = new Image(urls[1], "home logo");
                            homeLogo.setWidth("20px");
                            homeLogo.setHeight("20px");
                            homeLogo.getStyle().set("flex-shrink", "0");

                            topRow.add(awayLogo, homeLogo);
                        } else {
                            Image logo = new Image(existingPick.getLogoUrl(), "icon");
                            logo.setWidth("24px");
                            logo.setHeight("24px");
                            logo.getStyle().set("flex-shrink", "0");
                            topRow.add(logo);
                        }
                    }

                    String rawSelection = existingPick.getSelection();
                    String matchName;
                    String lineBadgeText;

                    if (rawSelection.contains(" O ")) {
                        String[] parts = rawSelection.split(" O ", 2);
                        matchName = parts[0];
                        lineBadgeText = "O " + (parts.length > 1 ? parts[1] : "");
                    } else if (rawSelection.contains(" U ")) {
                        String[] parts = rawSelection.split(" U ", 2);
                        matchName = parts[0];
                        lineBadgeText = "U " + (parts.length > 1 ? parts[1] : "");
                    } else {
                        int lastSpace = rawSelection.lastIndexOf(" ");
                        if (lastSpace != -1) {
                            matchName = rawSelection.substring(0, lastSpace);
                            lineBadgeText = rawSelection.substring(lastSpace + 1);
                        } else {
                            matchName = rawSelection;
                            lineBadgeText = "";
                        }
                    }

                    Span nameSpan = new Span(matchName);
                    nameSpan.addClassName("pick-card-text");
                    topRow.add(nameSpan);

                    com.vaadin.flow.component.html.Div bottomRow = new com.vaadin.flow.component.html.Div();
                    bottomRow.addClassName("pick-card-bottom");

                    String marketSuffix = "";
                    if ("1h_spread".equalsIgnoreCase(existingPick.getMarketType())
                            || "1h_total".equalsIgnoreCase(existingPick.getMarketType())) {
                        marketSuffix = " (1H)";
                    } else if ("away_team_total".equalsIgnoreCase(existingPick.getMarketType())
                            || "home_team_total".equalsIgnoreCase(existingPick.getMarketType())) {
                        marketSuffix = " (TT)";
                    }

                    Span lineBadge = new Span(lineBadgeText + marketSuffix + (gameLocked ? " 🔒" : ""));
                    lineBadge.addClassName("pick-line-badge");
                    bottomRow.add(lineBadge);

                    slotContent.add(topRow, bottomRow);
                    slotButton.setIcon(slotContent);

                    String status = existingPick.getStatus();
                    if ("WIN".equals(status)) {
                        slotButton.addClassName("pick-win");
                    } else if ("LOSS".equals(status)) {
                        slotButton.addClassName("pick-loss");
                    } else if ("PUSH".equals(status)) {
                        slotButton.addClassName("pick-push");
                    } else {
                        slotButton.addClassName("filled-slot-btn");
                    }
                }

                boolean effectiveWeekLocked = weekLocked && !isLeagueAdmin;
                boolean effectiveGameLocked = gameLocked && !isLeagueAdmin;

                // --- EMPTY SLOT PLACEHOLDER STYLING ---
                if (existingPick == null) {
                    slotButton.getStyle()
                            .set("border-radius", "10px")
                            .set("font-size", "0.875rem")
                            .set("font-weight", "500");

                    if (effectiveWeekLocked) {
                        slotButton.setText("🔒 Pick " + currentSlot + " — Locked");
                        slotButton.getStyle()
                                .set("color", "#475569")
                                .set("background-color", "rgba(15, 23, 42, 0.5)")
                                .set("border", "1px dashed #1e293b");
                    } else if (isOwnPick) {
                        slotButton.setText("+ Make Pick " + currentSlot);
                        slotButton.addClassName("empty-pick-slot-editable");
                        slotButton.getStyle()
                                .set("color", "#94a3b8")
                                .set("background-color", "rgba(30, 41, 59, 0.35)")
                                .set("border", "1.5px dashed #334155");
                    } else if (isLeagueAdmin) {
                        slotButton.setText("+ Add Pick " + currentSlot + " (Admin)");
                        slotButton.addClassName("empty-pick-slot-editable");
                        slotButton.getStyle()
                                .set("color", "#64748b")
                                .set("background-color", "rgba(30, 41, 59, 0.25)")
                                .set("border", "1.5px dashed #334155");
                    } else {
                        slotButton.setText("Pick " + currentSlot + " — Pending");
                        slotButton.getStyle()
                                .set("color", "#475569")
                                .set("background-color", "rgba(15, 23, 42, 0.35)")
                                .set("border", "1px dashed #1e293b");
                    }
                }

                // --- SLOT CLICK ROUTING ---
                if (existingPick != null && isLeagueAdmin) {
                    slotButton.getStyle().set("cursor", "pointer");
                    slotButton.addClickListener(event -> {
                        AdminPickEditDialog dialog = new AdminPickEditDialog(
                                existingPick,
                                pickRepo,
                                () -> renderPlayerColumns(boardGrid, sport, selectedWeek),
                                () -> {
                                    PickSelectionDialog pickDialog = new PickSelectionDialog(
                                            player, leagueId, currentSlot, sport, selectedWeek,
                                            oddsService, pickService, conferenceService, gameSyncService,
                                            () -> renderPlayerColumns(boardGrid, sport, selectedWeek)
                                    );
                                    pickDialog.open();
                                }
                        );
                        dialog.open();
                    });
                } else if (effectiveWeekLocked || effectiveGameLocked) {
                    slotButton.getStyle().set("cursor", "default");
                } else if (isOwnPick || isLeagueAdmin) {
                    slotButton.getStyle().set("cursor", "pointer");
                    slotButton.addClickListener(event -> {
                        PickSelectionDialog dialog = new PickSelectionDialog(
                                player, leagueId, currentSlot, sport, selectedWeek,
                                oddsService, pickService, conferenceService, gameSyncService,
                                () -> renderPlayerColumns(boardGrid, sport, selectedWeek)
                        );
                        dialog.open();
                    });
                } else {
                    slotButton.getStyle().set("cursor", "default");
                }

                playerCard.add(slotButton);
            }
            boardGrid.add(playerCard);
        }

        long now = System.currentTimeMillis();
        System.out.printf("Rendered week %d for %s in %dms [members=%dms | league=%dms | allRec=%dms | picks=%dms | games=%dms | uiLoop=%dms]%n",
                selectedWeek, sport, (now - startTime),
                (t1 - t0), (t2 - t1), (t3 - t2), (t4 - t3), (t5 - t4), (now - uiLoopStart));
    }
    private String formatWeekLabel(String sport, Integer week) {
        if ("NFL".equalsIgnoreCase(sport)) return "Week " + week;
        if ("NCAAF".equalsIgnoreCase(sport)) {
            if (week <= 13) return "Week " + week;
            if (week == 14) return "Week 14 (Conf. Champs)";
            if (week == 15) return "Week 15 (Army-Navy)";
            if (week == 16) return "CFP Round 1";
            if (week == 17) return "CFP Quarterfinals";
            if (week == 18) return "CFP Semifinals";
            if (week == 19) return "National Championship";
        }
        return "Week " + week;
    }

    private String getSlateSundayForWeek(int ncaafWeek) {
        java.time.ZonedDateTime week0Sunday = java.time.ZonedDateTime.of(2026, 8, 23, 0, 0, 0, 0, java.time.ZoneId.of("America/Los_Angeles"));
        return week0Sunday.plusWeeks(ncaafWeek).format(java.time.format.DateTimeFormatter.ofPattern("MMM d"));
    }

    private boolean isWeekLocked(String sport, int weekNumber) {
        java.time.Instant[] window = GameSyncService.getWeekWindow(sport, weekNumber);
        return java.time.Instant.now().isAfter(window[1]);
    }

    private int calculateCurrentWeek(String sport) {
        java.time.ZoneId zone = java.time.ZoneId.of("America/Los_Angeles");
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(zone);

        if ("NCAAF".equalsIgnoreCase(sport)) {
            java.time.ZonedDateTime week1Start = java.time.ZonedDateTime.of(2026, 8, 30, 0, 0, 0, 0, zone);
            if (now.isBefore(week1Start)) return 0;
            if (now.isBefore(java.time.ZonedDateTime.of(2026, 11, 29, 0, 0, 0, 0, zone))) {
                long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(week1Start, now);
                return (int) (daysBetween / 7) + 1; // Weeks 1-13
            }
            if (now.isBefore(java.time.ZonedDateTime.of(2026, 12, 7, 0, 0, 0, 0, zone))) return 14;
            if (now.isBefore(java.time.ZonedDateTime.of(2026, 12, 14, 0, 0, 0, 0, zone))) return 15;
            if (now.isBefore(java.time.ZonedDateTime.of(2026, 12, 21, 0, 0, 0, 0, zone))) return 16;
            if (now.isBefore(java.time.ZonedDateTime.of(2027, 1, 4, 0, 0, 0, 0, zone))) return 17;
            if (now.isBefore(java.time.ZonedDateTime.of(2027, 1, 18, 0, 0, 0, 0, zone))) return 18;
            return 19;
        }

        java.time.ZonedDateTime week1Start = java.time.ZonedDateTime.of(2026, 9, 8, 0, 0, 0, 0, zone);
        if (now.isBefore(week1Start)) return 1;
        long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(week1Start, now);
        return Math.min((int) (daysBetween / 7) + 1, 18);
    }

    private String getCurrentSlateSunday() {
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(java.time.ZoneId.of("America/Los_Angeles"));

        if (now.getDayOfWeek() == java.time.DayOfWeek.MONDAY) {
            now = now.minusDays(1);
        } else if (now.getDayOfWeek() == java.time.DayOfWeek.TUESDAY) {
            now = now.plusDays(5);
        }

        while (now.getDayOfWeek() != java.time.DayOfWeek.SUNDAY) {
            now = now.plusDays(1);
        }

        return now.format(java.time.format.DateTimeFormatter.ofPattern("MMM d"));
    }

    private boolean isCurrentUserPremium() {
        // 1. Check league-wide PRO access first
        VaadinSession session = VaadinSession.getCurrent();
        Long currentLeagueId = session != null ? (Long) session.getAttribute("league_id") : null;
        if (currentLeagueId != null) {
            boolean isPremiumLeague = leagueRepo.findById(currentLeagueId)
                    .map(League::isPremium)
                    .orElse(false);
            if (isPremiumLeague) {
                return true;
            }
        }

        // 2. Fallback to individual Player PRO access
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;

        String email = null;
        String name = null;
        if (auth.getPrincipal() instanceof org.springframework.security.oauth2.core.user.OAuth2User oauthUser) {
            email = oauthUser.getAttribute("email");
            name = oauthUser.getAttribute("name");
            if (name == null) name = oauthUser.getAttribute("given_name");
        }
        if (name == null || name.isBlank()) {
            name = auth.getName();
        }

        final String finalEmail = email != null ? email.trim().toLowerCase() : "";
        final String finalName = name != null ? name.trim().toLowerCase() : "";

        List<Player> allPlayers = playerRepo.findAll();

        // Exact email match takes priority over partial name match
        if (!finalEmail.isEmpty()) {
            var byEmail = allPlayers.stream()
                    .filter(p -> p.getEmail() != null && p.getEmail().equalsIgnoreCase(finalEmail))
                    .findFirst();
            if (byEmail.isPresent()) {
                return byEmail.get().isPremium();
            }
        }

        if (!finalName.isEmpty()) {
            return allPlayers.stream()
                    .filter(p -> p.getName() != null &&
                            (finalName.contains(p.getName().toLowerCase()) || p.getName().toLowerCase().contains(finalName)))
                    .findFirst()
                    .map(Player::isPremium)
                    .orElse(false);
        }

        return false;
    }

    private Player findCurrentPlayer() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return null;

        String email = null;
        String name = null;
        if (auth.getPrincipal() instanceof org.springframework.security.oauth2.core.user.OAuth2User oauthUser) {
            email = oauthUser.getAttribute("email");
            name = oauthUser.getAttribute("name");
            if (name == null) name = oauthUser.getAttribute("given_name");
        }
        if (name == null || name.isBlank()) {
            name = auth.getName();
        }

        final String finalEmail = email != null ? email.trim().toLowerCase() : "";
        final String finalName = name != null ? name.trim().toLowerCase() : "";

        List<Player> allPlayers = playerRepo.findAll();

        if (!finalEmail.isEmpty()) {
            var byEmail = allPlayers.stream()
                    .filter(p -> p.getEmail() != null && p.getEmail().equalsIgnoreCase(finalEmail))
                    .findFirst();
            if (byEmail.isPresent()) return byEmail.get();
        }

        if (!finalName.isEmpty()) {
            return allPlayers.stream()
                    .filter(p -> p.getName() != null &&
                            (finalName.contains(p.getName().toLowerCase()) || p.getName().toLowerCase().contains(finalName)))
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    private String getCurrentUserEmail(Player player) {
        if (player != null && player.getEmail() != null && !player.getEmail().isBlank()) {
            return player.getEmail();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof org.springframework.security.oauth2.core.user.OAuth2User oauthUser) {
            return oauthUser.getAttribute("email");
        }
        return null;
    }

    private int getEffectivePicksPerWeek(String sport, int weekNumber, int leaguePicksPerWeek) {
        if ("NCAAF".equalsIgnoreCase(sport)) {
            int maxForWeek = switch (weekNumber) {
                case 15 -> 1; // Army-Navy (change to 2 if you allow both spread + O/U)
                case 18 -> 2; // CFP Semifinals (2 games)
                case 19 -> 1; // National Championship (1 game)
                default -> leaguePicksPerWeek;
            };
            return Math.min(leaguePicksPerWeek, maxForWeek);
        }
        return leaguePicksPerWeek;
    }
}