package com.pickem.app.ui;

import com.pickem.app.model.Game;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.tabs.TabSheetVariant;

public class MoreOddsDialog extends Dialog {

    @FunctionalInterface
    public interface PickSelectionHandler {
        void onSelect(String selection, String logoUrl, Double lockedPoint, String marketType, String selectionSide);
    }

    public MoreOddsDialog(Game game,
                          String awayLogoUrl,
                          String homeLogoUrl,
                          String dualLogoUrls,
                          boolean isLiveOrFinished,
                          PickSelectionHandler onSelect) {

        getElement().setAttribute("theme", "dark");
        setHeaderTitle(game.getAwayTeam() + " @ " + game.getHomeTeam());
        setWidth("min(94vw, 460px)");
        setCloseOnOutsideClick(true);
        setCloseOnEsc(true);

        Button closeBtn = new Button(VaadinIcon.CLOSE.create(), e -> close());
        closeBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
        getHeader().add(closeBtn);

        TabSheet tabSheet = new TabSheet();
        tabSheet.setWidthFull();
        tabSheet.addThemeVariants(TabSheetVariant.LUMO_TABS_SMALL);

        tabSheet.add("1st Half", buildFirstHalfTab(game, awayLogoUrl, homeLogoUrl, dualLogoUrls, isLiveOrFinished, onSelect));
        tabSheet.add("Team Totals", buildTeamTotalsTab(game, awayLogoUrl, homeLogoUrl, isLiveOrFinished, onSelect));
        add(tabSheet);
    }

    private VerticalLayout buildTeamTotalsTab(Game game,
                                              String awayLogoUrl,
                                              String homeLogoUrl,
                                              boolean isLiveOrFinished,
                                              PickSelectionHandler onSelect) {
        VerticalLayout content = new VerticalLayout();
        content.setWidthFull();
        content.setPadding(false);
        content.setSpacing(true);
        content.getStyle().set("padding-top", "12px");

        boolean hasAnyTt = game.getAwayTeamTotal() != null || game.getHomeTeamTotal() != null;

        if (!hasAnyTt) {
            Span empty = new Span("Team Total lines aren't posted yet for this game.");
            empty.getStyle().set("color", "#94a3b8").set("font-size", "0.85rem").set("padding", "12px 0");
            content.add(empty);
            return content;
        }

        // --- AWAY TEAM TOTAL ---
        content.add(sectionLabel(game.getAwayTeam() + " Team Total"));
        Div awayGrid = createTwoColGrid();

        Button awayOverBtn = buildOddsBtn(
                "Over",
                game.getAwayTeamTotal(),
                false,
                isLiveOrFinished,
                () -> {
                    double pt = game.getAwayTeamTotal();
                    onSelect.onSelect(game.getAwayTeam() + " O " + pt, awayLogoUrl, pt, "away_team_total", "Over");
                    close();
                }
        );

        Button awayUnderBtn = buildOddsBtn(
                "Under",
                game.getAwayTeamTotal(),
                false,
                isLiveOrFinished,
                () -> {
                    double pt = game.getAwayTeamTotal();
                    onSelect.onSelect(game.getAwayTeam() + " U " + pt, awayLogoUrl, pt, "away_team_total", "Under");
                    close();
                }
        );

        awayGrid.add(awayOverBtn, awayUnderBtn);
        content.add(awayGrid);

        // --- HOME TEAM TOTAL ---
        content.add(sectionLabel(game.getHomeTeam() + " Team Total"));
        Div homeGrid = createTwoColGrid();

        Button homeOverBtn = buildOddsBtn(
                "Over",
                game.getHomeTeamTotal(),
                false,
                isLiveOrFinished,
                () -> {
                    double pt = game.getHomeTeamTotal();
                    onSelect.onSelect(game.getHomeTeam() + " O " + pt, homeLogoUrl, pt, "home_team_total", "Over");
                    close();
                }
        );

        Button homeUnderBtn = buildOddsBtn(
                "Under",
                game.getHomeTeamTotal(),
                false,
                isLiveOrFinished,
                () -> {
                    double pt = game.getHomeTeamTotal();
                    onSelect.onSelect(game.getHomeTeam() + " U " + pt, homeLogoUrl, pt, "home_team_total", "Under");
                    close();
                }
        );

        homeGrid.add(homeOverBtn, homeUnderBtn);
        content.add(homeGrid);

        return content;
    }

    private VerticalLayout buildFirstHalfTab(Game game,
                                             String awayLogoUrl,
                                             String homeLogoUrl,
                                             String dualLogoUrls,
                                             boolean isLiveOrFinished,
                                             PickSelectionHandler onSelect) {
        VerticalLayout content = new VerticalLayout();
        content.setWidthFull();
        content.setPadding(false);
        content.setSpacing(true);
        content.getStyle().set("padding-top", "12px");

        String matchName = game.getAwayTeam() + " @ " + game.getHomeTeam();
        boolean hasAny1h = game.getFirstHalfAwaySpread() != null
                || game.getFirstHalfHomeSpread() != null
                || game.getFirstHalfOverTotal() != null
                || game.getFirstHalfUnderTotal() != null;

        if (!hasAny1h) {
            Span empty = new Span("1st Half lines aren't posted yet for this game.");
            empty.getStyle().set("color", "#94a3b8").set("font-size", "0.85rem").set("padding", "12px 0");
            content.add(empty);
            return content;
        }

        // --- 1ST HALF SPREAD ---
        content.add(sectionLabel("1st Half Spread"));
        Div spreadGrid = createTwoColGrid();

        Button away1hBtn = buildOddsBtn(
                game.getAwayTeam(),
                game.getFirstHalfAwaySpread(),
                true,
                isLiveOrFinished,
                () -> {
                    double pt = game.getFirstHalfAwaySpread();
                    String ptStr = pt > 0 ? "+" + pt : String.valueOf(pt);
                    onSelect.onSelect(game.getAwayTeam() + " " + ptStr, awayLogoUrl, pt, "1h_spread", game.getAwayTeam());
                    close();
                }
        );

        Button home1hBtn = buildOddsBtn(
                game.getHomeTeam(),
                game.getFirstHalfHomeSpread(),
                true,
                isLiveOrFinished,
                () -> {
                    double pt = game.getFirstHalfHomeSpread();
                    String ptStr = pt > 0 ? "+" + pt : String.valueOf(pt);
                    onSelect.onSelect(game.getHomeTeam() + " " + ptStr, homeLogoUrl, pt, "1h_spread", game.getHomeTeam());
                    close();
                }
        );

        spreadGrid.add(away1hBtn, home1hBtn);
        content.add(spreadGrid);

        // --- 1ST HALF TOTAL ---
        content.add(sectionLabel("1st Half Total"));
        Div totalGrid = createTwoColGrid();

        Button over1hBtn = buildOddsBtn(
                "Over",
                game.getFirstHalfOverTotal(),
                false,
                isLiveOrFinished,
                () -> {
                    double pt = game.getFirstHalfOverTotal();
                    onSelect.onSelect(matchName + " O " + pt, dualLogoUrls, pt, "1h_total", "Over");
                    close();
                }
        );

        Button under1hBtn = buildOddsBtn(
                "Under",
                game.getFirstHalfUnderTotal(),
                false,
                isLiveOrFinished,
                () -> {
                    double pt = game.getFirstHalfUnderTotal();
                    onSelect.onSelect(matchName + " U " + pt, dualLogoUrls, pt, "1h_total", "Under");
                    close();
                }
        );

        totalGrid.add(over1hBtn, under1hBtn);
        content.add(totalGrid);

        return content;
    }

    private VerticalLayout buildComingSoonTab(String message) {
        VerticalLayout tab = new VerticalLayout();
        tab.setWidthFull();
        tab.setPadding(false);
        tab.getStyle().set("padding", "20px 4px");

        Span placeholder = new Span(message);
        placeholder.getStyle().set("color", "#64748b").set("font-size", "0.85rem");
        tab.add(placeholder);
        return tab;
    }

    private Div createTwoColGrid() {
        Div grid = new Div();
        grid.setWidthFull();
        grid.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "1fr 1fr")
                .set("gap", "8px")
                .set("box-sizing", "border-box");
        return grid;
    }

    private Span sectionLabel(String text) {
        Span label = new Span(text);
        label.getStyle()
                .set("color", "#94a3b8")
                .set("font-size", "0.72rem")
                .set("font-weight", "700")
                .set("text-transform", "uppercase")
                .set("letter-spacing", "0.04em")
                .set("margin-top", "4px");
        return label;
    }

    private Button buildOddsBtn(String label, Double point, boolean isSpread, boolean isLocked, Runnable onClick) {
        Button btn = new Button();
        btn.addClassName("odds-btn");
        btn.getStyle()
                .set("width", "100%")
                .set("min-width", "0")
                .set("height", "auto")
                .set("padding", "8px 6px")
                .set("line-height", "1.2");

        Div stack = new Div();
        stack.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("align-items", "center")
                .set("width", "100%")
                .set("overflow", "hidden");

        Span topText = new Span(label);
        topText.getStyle()
                .set("font-size", "0.72rem")
                .set("font-weight", "500")
                .set("color", "#cbd5e1")
                .set("white-space", "nowrap")
                .set("overflow", "hidden")
                .set("text-overflow", "ellipsis")
                .set("max-width", "100%");

        Span bottomText = new Span();
        bottomText.getStyle()
                .set("font-size", "0.85rem")
                .set("font-weight", "700")
                .set("color", "#38bdf8");

        if (isLocked) {
            bottomText.setText("Locked");
            bottomText.getStyle().set("color", "#64748b");
            btn.setEnabled(false);
        } else if (point == null) {
            bottomText.setText("N/A");
            bottomText.getStyle().set("color", "#64748b");
            btn.setEnabled(false);
        } else {
            String formatted = isSpread
                    ? (point > 0 ? "+" + point : String.valueOf(point))
                    : String.valueOf(point);
            bottomText.setText(formatted);
            btn.addClickListener(e -> onClick.run());
        }

        stack.add(topText, bottomText);
        btn.setIcon(stack);
        return btn;
    }
}