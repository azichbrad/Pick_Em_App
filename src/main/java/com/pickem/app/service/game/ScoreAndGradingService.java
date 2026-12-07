package com.pickem.app.service.game;

import com.fasterxml.jackson.databind.JsonNode;
import com.pickem.app.model.Game;
import com.pickem.app.model.Pick;
import com.pickem.app.model.Player;
import com.pickem.app.model.PlayerRecord;
import com.pickem.app.repository.GameRepository;
import com.pickem.app.repository.PickRepository;
import com.pickem.app.repository.PlayerRecordRepository;
import com.pickem.app.service.api.CfbdSyncService;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.ArrayList;
import java.util.Set;
import java.util.HashSet;

@Service
public class ScoreAndGradingService {

    private final GameRepository gameRepository;
    private final PickRepository pickRepository;
    private final PlayerRecordRepository playerRecordRepo;
    private final RestTemplate restTemplate;
    private final CfbdSyncService cfbdSyncService;

    public ScoreAndGradingService(GameRepository gameRepository,
                                  PickRepository pickRepository,
                                  PlayerRecordRepository playerRecordRepo,
                                  RestTemplateBuilder restTemplateBuilder, CfbdSyncService cfbdSyncService) {
        this.gameRepository = gameRepository;
        this.pickRepository = pickRepository;
        this.playerRecordRepo = playerRecordRepo;
        this.restTemplate = restTemplateBuilder.build();
        this.cfbdSyncService = cfbdSyncService;
    }

    // 1. ACTIVE GAMEDAY SYNC: Runs every hour on game days (includes Wed/Fri bowls & CFP)
    @Scheduled(cron = "0 0 * * * WED,THU,FRI,SAT,SUN,MON", zone = "America/Los_Angeles")
    public void hourlyActiveSync() {
        System.out.println("Starting active gameday ESPN score sync...");
        processEspnScores(fetchEspnScores("NCAAF"), "NCAAF");
        processEspnScores(fetchEspnScores("NFL"), "NFL");
        System.out.println("Active gameday ESPN sync completed.");
    }

    // 2. OFF-DAY SYNC: Runs every 6 hours on Tuesday to catch late corrections
    @Scheduled(cron = "0 0 */6 * * TUE", zone = "America/Los_Angeles")
    public void offDaySync() {
        System.out.println("Starting off-day ESPN score sync...");
        processEspnScores(fetchEspnScores("NCAAF"), "NCAAF");
        processEspnScores(fetchEspnScores("NFL"), "NFL");
        System.out.println("Off-day ESPN sync completed.");
    }

    // @Scheduled(cron = "0 0 2 * * TUE,WED", zone = "America/Los_Angeles")
    public void nightlyDeepSync() {
        System.out.println("Starting heavy nightly deep ESPN score sync...");
        processEspnScores(fetchEspnScores("NCAAF"), "NCAAF");
        processEspnScores(fetchEspnScores("NFL"), "NFL");
        System.out.println("Nightly deep ESPN sync completed.");
    }

    // 1. The ESPN Scraper
    private List<JsonNode> fetchEspnScores(String sport) {
        List<JsonNode> completedGames = new ArrayList<>();
        java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("America/Los_Angeles"));

        for (int i = 0; i <= 4; i++) {
            String dateStr = today.minusDays(i).format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);

            // Reverted back to groups=80 to fix the 400 Bad Request
            String url = "NFL".equalsIgnoreCase(sport)
                    ? "https://site.api.espn.com/apis/site/v2/sports/football/nfl/scoreboard?dates=" + dateStr
                    : "https://site.api.espn.com/apis/site/v2/sports/football/college-football/scoreboard?groups=80&limit=300&dates=" + dateStr;

            try {
                HttpHeaders headers = new HttpHeaders();
                headers.set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
                headers.set("Accept", "application/json");

                HttpEntity<String> entity = new HttpEntity<>(headers);
                ResponseEntity<JsonNode> response = restTemplate.exchange(url, HttpMethod.GET, entity, JsonNode.class);

                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    JsonNode events = response.getBody().path("events");
                    for (JsonNode event : events) {
                        JsonNode statusNode = event.path("status").path("type");

                        // Check the boolean instead of the string to catch "STATUS_FINAL_OT"
                        boolean isCompleted = statusNode.path("completed").asBoolean(false);
                        if (isCompleted) {
                            completedGames.add(event);
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("❌ Failed to fetch ESPN scores for " + sport + " on " + dateStr + ": " + e.getMessage());
            }
        }
        return completedGames;
    }

    // 2. The JSON Parser & Matcher
    private void processEspnScores(List<JsonNode> espnGames, String sport) {
        if (espnGames.isEmpty()) {
            System.out.println("⚠️ WARNING: No completed ESPN games found for " + sport);
            return;
        }

        System.out.println("🔍 Processing " + espnGames.size() + " completed ESPN games for " + sport);
        List<Game> allGames = gameRepository.findAll();
        Set<String> matchedEspnGames = new HashSet<>();

        for (JsonNode espnGame : espnGames) {
            JsonNode competition = espnGame.path("competitions").get(0);
            JsonNode competitors = competition.path("competitors");
            java.time.Instant espnKickoff = parseEspnDate(espnGame.path("date").asText(""));

            String team1Name = "", team2Name = "";
            int team1Score = 0, team2Score = 0;
            Integer team1FirstHalf = null, team2FirstHalf = null;

            for (JsonNode competitor : competitors) {
                String name = competitor.path("team").path("displayName").asText("");
                int score = competitor.path("score").asInt(0);

                Integer firstHalf = null;
                JsonNode linescores = competitor.path("linescores");
                if (linescores.isArray() && linescores.size() >= 2) {
                    firstHalf = linescores.get(0).path("value").asInt(0)
                            + linescores.get(1).path("value").asInt(0);
                }

                if (team1Name.isEmpty()) {
                    team1Name = name;
                    team1Score = score;
                    team1FirstHalf = firstHalf;
                } else {
                    team2Name = name;
                    team2Score = score;
                    team2FirstHalf = firstHalf;
                }
            }

            for (Game dbGame : allGames) {
                if (dbGame.getSport() != null && !sport.equalsIgnoreCase(dbGame.getSport())) continue;
                if (dbGame.getCommenceTime() != null && dbGame.getCommenceTime().isAfter(java.time.Instant.now())) continue;

                // Prevent rematch collisions by requiring kickoff dates to be within 48 hours
                if (espnKickoff != null && dbGame.getCommenceTime() != null) {
                    long hoursDiff = Math.abs(java.time.Duration.between(dbGame.getCommenceTime(), espnKickoff).toHours());
                    if (hoursDiff > 48) continue;
                }

                boolean directMatch = isTeamMatch(dbGame.getHomeTeam(), team1Name) && isTeamMatch(dbGame.getAwayTeam(), team2Name);
                boolean swappedMatch = isTeamMatch(dbGame.getHomeTeam(), team2Name) && isTeamMatch(dbGame.getAwayTeam(), team1Name);

                if (directMatch || swappedMatch) {
                    matchedEspnGames.add(team1Name + "_" + team2Name);

                    // Already graded — skip redundant DB write
                    if (Boolean.TRUE.equals(dbGame.getCompleted())) {
                        break;
                    }

                    System.out.println("🎯 MATCH FOUND IN DB FOR: " + dbGame.getAwayTeam() + " @ " + dbGame.getHomeTeam());

                    if (isTeamMatch(dbGame.getHomeTeam(), team1Name)) {
                        dbGame.setHomeScore(team1Score);
                        dbGame.setAwayScore(team2Score);
                        dbGame.setHomeFirstHalfScore(team1FirstHalf);
                        dbGame.setAwayFirstHalfScore(team2FirstHalf);
                    } else {
                        dbGame.setHomeScore(team2Score);
                        dbGame.setAwayScore(team1Score);
                        dbGame.setHomeFirstHalfScore(team2FirstHalf);
                        dbGame.setAwayFirstHalfScore(team1FirstHalf);
                    }

                    dbGame.setCompleted(true);
                    gameRepository.save(dbGame);
                    System.out.println("✅ Graded via ESPN: " + dbGame.getAwayTeam() + " (" + dbGame.getAwayScore() + ") @ " + dbGame.getHomeTeam() + " (" + dbGame.getHomeScore() + ")");

                    gradePicksForGame(dbGame);
                    break;
                }
            }
        }

        // --- THE UNMATCHED GAMES LOGGER ---
        int unmatchedCount = 0;
        System.out.println("--------------------------------------------------");
        for (JsonNode espnGame : espnGames) {
            JsonNode competition = espnGame.path("competitions").get(0);
            JsonNode competitors = competition.path("competitors");
            String t1 = competitors.get(0).path("team").path("displayName").asText("");
            String t2 = competitors.get(1).path("team").path("displayName").asText("");

            if (!matchedEspnGames.contains(t1 + "_" + t2) && !matchedEspnGames.contains(t2 + "_" + t1)) {
                unmatchedCount++;
                System.out.println("⚠️ Unmatched ESPN Game: " + t1 + " vs " + t2);
            }
        }
        System.out.println("--------------------------------------------------");
        System.out.println("Matched " + (espnGames.size() - unmatchedCount) + " out of " + espnGames.size() + " completed ESPN games.");
    }

    private java.time.Instant parseEspnDate(String isoDate) {
        if (isoDate == null || isoDate.isBlank()) return null;
        try {
            return java.time.OffsetDateTime.parse(isoDate).toInstant();
        } catch (Exception e) {
            return null;
        }
    }

    @Transactional
    public void gradePicksForGame(Game game) {
        List<Pick> picks = pickRepository.findByGameIdAndStatus(game.getId(), "PENDING");

        for (Pick pick : picks) {
            String newStatus = "PENDING";

            if ("spread".equalsIgnoreCase(pick.getMarketType())) {
                double spread = pick.getLockedPoint();
                if (pick.getSelectionSide().trim().equalsIgnoreCase(game.getHomeTeam().trim())) {
                    double adjustedHome = game.getHomeScore() + spread;
                    if (adjustedHome > game.getAwayScore()) newStatus = "WIN";
                    else if (adjustedHome < game.getAwayScore()) newStatus = "LOSS";
                    else newStatus = "PUSH";
                } else {
                    double adjustedAway = game.getAwayScore() + spread;
                    if (adjustedAway > game.getHomeScore()) newStatus = "WIN";
                    else if (adjustedAway < game.getHomeScore()) newStatus = "LOSS";
                    else newStatus = "PUSH";
                }
            }
            else if ("total".equalsIgnoreCase(pick.getMarketType())) {
                double totalScore = game.getHomeScore() + game.getAwayScore();
                double lockedTotal = pick.getLockedPoint();
                if ("Over".equalsIgnoreCase(pick.getSelectionSide().trim())) {
                    if (totalScore > lockedTotal) newStatus = "WIN";
                    else if (totalScore < lockedTotal) newStatus = "LOSS";
                    else newStatus = "PUSH";
                } else if ("Under".equalsIgnoreCase(pick.getSelectionSide().trim())) {
                    if (totalScore < lockedTotal) newStatus = "WIN";
                    else if (totalScore > lockedTotal) newStatus = "LOSS";
                    else newStatus = "PUSH";
                }
            }else if ("1h_spread".equalsIgnoreCase(pick.getMarketType())) {
                if (game.getHomeFirstHalfScore() != null && game.getAwayFirstHalfScore() != null) {
                    double spread = pick.getLockedPoint();
                    if (pick.getSelectionSide().trim().equalsIgnoreCase(game.getHomeTeam().trim())) {
                        double adjustedHome = game.getHomeFirstHalfScore() + spread;
                        if (adjustedHome > game.getAwayFirstHalfScore()) newStatus = "WIN";
                        else if (adjustedHome < game.getAwayFirstHalfScore()) newStatus = "LOSS";
                        else newStatus = "PUSH";
                    } else {
                        double adjustedAway = game.getAwayFirstHalfScore() + spread;
                        if (adjustedAway > game.getHomeFirstHalfScore()) newStatus = "WIN";
                        else if (adjustedAway < game.getHomeFirstHalfScore()) newStatus = "LOSS";
                        else newStatus = "PUSH";
                    }
                }
            }
            else if ("1h_total".equalsIgnoreCase(pick.getMarketType())) {
                if (game.getHomeFirstHalfScore() != null && game.getAwayFirstHalfScore() != null) {
                    double total1h = game.getHomeFirstHalfScore() + game.getAwayFirstHalfScore();
                    double lockedTotal = pick.getLockedPoint();
                    if ("Over".equalsIgnoreCase(pick.getSelectionSide().trim())) {
                        if (total1h > lockedTotal) newStatus = "WIN";
                        else if (total1h < lockedTotal) newStatus = "LOSS";
                        else newStatus = "PUSH";
                    } else if ("Under".equalsIgnoreCase(pick.getSelectionSide().trim())) {
                        if (total1h < lockedTotal) newStatus = "WIN";
                        else if (total1h > lockedTotal) newStatus = "LOSS";
                        else newStatus = "PUSH";
                    }
                }
            }else if ("away_team_total".equalsIgnoreCase(pick.getMarketType())
                    || "home_team_total".equalsIgnoreCase(pick.getMarketType())) {
                Integer teamScore = "home_team_total".equalsIgnoreCase(pick.getMarketType())
                        ? game.getHomeScore()
                        : game.getAwayScore();

                if (teamScore != null) {
                    double lockedTotal = pick.getLockedPoint();
                    if ("Over".equalsIgnoreCase(pick.getSelectionSide().trim())) {
                        if (teamScore > lockedTotal) newStatus = "WIN";
                        else if (teamScore < lockedTotal) newStatus = "LOSS";
                        else newStatus = "PUSH";
                    } else if ("Under".equalsIgnoreCase(pick.getSelectionSide().trim())) {
                        if (teamScore < lockedTotal) newStatus = "WIN";
                        else if (teamScore > lockedTotal) newStatus = "LOSS";
                        else newStatus = "PUSH";
                    }
                }
            }

            pick.setStatus(newStatus);
            pickRepository.save(pick);

            if (pick.getPlayer() != null && pick.getWeekNumber() != null && pick.getLeagueId() != null) {
                updatePlayerRecords(pick.getPlayer(), game.getSport(), pick.getWeekNumber(), pick.getLeagueId());
            }
        }
    }

    private void updatePlayerRecords(Player player, String sport, int weekNumber, Long leagueId) {
        List<Pick> allSportPicks = pickRepository.findByLeagueIdAndPlayerIdAndSport(leagueId, player.getId(), sport);
        int weeklyWins = 0, weeklyLosses = 0, weeklyPushes = 0;

        for (Pick p : allSportPicks) {
            boolean isWin = "WIN".equals(p.getStatus());
            boolean isLoss = "LOSS".equals(p.getStatus());
            boolean isPush = "PUSH".equals(p.getStatus());

            if (p.getWeekNumber() != null && p.getWeekNumber() == weekNumber) {
                if (isWin) weeklyWins++;
                if (isLoss) weeklyLosses++;
                if (isPush) weeklyPushes++;
            }
        }

        PlayerRecord weeklyRecord = playerRecordRepo.findByLeagueIdAndPlayerIdAndSportAndWeekNumber(leagueId, player.getId(), sport, weekNumber)
                .orElse(new PlayerRecord(player, sport, weekNumber, leagueId));

        weeklyRecord.setWins(weeklyWins);
        weeklyRecord.setLosses(weeklyLosses);
        weeklyRecord.setPushes(weeklyPushes);
        playerRecordRepo.save(weeklyRecord);
    }

    private boolean isTeamMatch(String dbTeam, String apiTeam) {
        return com.pickem.app.util.TeamNameNormalizer.isSameTeam(dbTeam, apiTeam);
    }

    public void printTeamNameComparison() {
        System.out.println("==================================================");
        System.out.println("           TEAM NAME MATCHING SCORECARD           ");
        System.out.println("==================================================");

        List<JsonNode> espnGames = fetchEspnScores("NCAAF");
        List<Game> dbGames = gameRepository.findAll().stream()
                .filter(g -> "NCAAF".equalsIgnoreCase(g.getSport()))
                .toList();

        int matchedCount = 0;
        int unmatchedCount = 0;

        for (JsonNode espnGame : espnGames) {
            JsonNode competitors = espnGame.path("competitions").get(0).path("competitors");
            String espnAway = competitors.get(1).path("team").path("displayName").asText("");
            String espnHome = competitors.get(0).path("team").path("displayName").asText("");

            boolean foundInDb = false;
            for (Game dbGame : dbGames) {
                boolean direct = isTeamMatch(dbGame.getHomeTeam(), espnHome) && isTeamMatch(dbGame.getAwayTeam(), espnAway);
                boolean swapped = isTeamMatch(dbGame.getHomeTeam(), espnAway) && isTeamMatch(dbGame.getAwayTeam(), espnHome);
                if (direct || swapped) {
                    foundInDb = true;
                    break;
                }
            }

            if (foundInDb) {
                matchedCount++;
                System.out.println("✅ MATCHED: " + espnAway + " @ " + espnHome);
            } else {
                unmatchedCount++;
                System.out.println("❌ UNMATCHED IN DB: " + espnAway + " @ " + espnHome);
            }
        }

        System.out.println("--------------------------------------------------");
        System.out.println("Total ESPN Games: " + espnGames.size());
        System.out.println("Successfully Matched: " + matchedCount);
        System.out.println("Still Unmatched: " + unmatchedCount);
        System.out.println("==================================================");

        System.out.println("--- ALL GAMES CURRENTLY IN DATABASE ---");
        List<Game> allDbGames = gameRepository.findAll();
        for (Game g : allDbGames) {
            if ("NCAAF".equalsIgnoreCase(g.getSport())) {
                System.out.println("DB Game: " + g.getAwayTeam() + " @ " + g.getHomeTeam());
            }
        }
    }
}