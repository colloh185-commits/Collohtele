package analytics

import (
	"strings"
	"testing"
	"time"
)

func TestRecordPostEvent_ExcludesSelfViewsAndDeduplicatesDailyReach(t *testing.T) {
	svc := NewService()
	base := time.Date(2026, 12, 20, 12, 0, 0, 0, time.UTC)
	svc.SetNowFunc(func() time.Time { return base })

	if svc.RecordPostEvent("u_owner", "u_owner", "p1", "view", "for_you", 0, 0) {
		t.Fatal("expected self-view to be excluded")
	}
	if !svc.RecordPostEvent("u_owner", "u_viewer", "p1", "view", "for_you", 0, 0) {
		t.Fatal("expected first non-self view to succeed")
	}
	if svc.RecordPostEvent("u_owner", "u_viewer", "p1", "view", "for_you", 0, 0) {
		t.Fatal("expected immediate repeat view inside cooldown to be throttled")
	}

	svc.SetNowFunc(func() time.Time { return base.Add(20 * time.Second) })
	if !svc.RecordPostEvent("u_owner", "u_viewer", "p1", "view", "search", 0, 0) {
		t.Fatal("expected view after cooldown to increment raw views")
	}

	ov := svc.BuildOverview("u_owner", "7d", 10, []PostSnapshot{
		{PostID: "p1", AuthorUserID: "u_owner", Mode: "video", Views: 2},
	})
	if ov.TotalViews != 2 {
		t.Fatalf("expected 2 total views, got %d", ov.TotalViews)
	}
	if ov.UniqueReach != 1 {
		t.Fatalf("expected 1 unique daily reach, got %d", ov.UniqueReach)
	}
}

func TestBuildPostInsights_DeniesNonOwner(t *testing.T) {
	svc := NewService()
	_, ok := svc.BuildPostInsights("u_intruder", "30d", PostSnapshot{
		PostID:       "p1",
		AuthorUserID: "u_owner",
	})
	if ok {
		t.Fatal("expected non-owner insight lookup to be denied")
	}
}

func TestBuildTimeseries_ZeroFilledAndComputesDeltas(t *testing.T) {
	svc := NewService()
	now := time.Date(2026, 12, 20, 12, 0, 0, 0, time.UTC)
	svc.SetNowFunc(func() time.Time { return now.AddDate(0, 0, -9) })
	svc.RecordPostEvent("u_owner", "u_v1", "p1", "view", "for_you", 0, 0)

	svc.SetNowFunc(func() time.Time { return now })
	svc.RecordPostEvent("u_owner", "u_v1", "p1", "view", "for_you", 0, 0)
	svc.RecordPostEvent("u_owner", "u_v2", "p1", "view", "profile", 0, 0)

	ts := svc.BuildTimeseries("u_owner", "7d", "reach")
	if len(ts.Points) != 7 {
		t.Fatalf("expected 7 zero-filled buckets, got %d", len(ts.Points))
	}
	if ts.Total != 2 || ts.PreviousTotal != 1 {
		t.Fatalf("expected cur=2 prev=1, got cur=%d prev=%d", ts.Total, ts.PreviousTotal)
	}
	if ts.DeltaPct == nil || *ts.DeltaPct != 100.0 {
		t.Fatalf("expected +100.0%% delta, got %v", ts.DeltaPct)
	}
}

func TestBuildSafeCSV_NeutralizesFormulaInjection(t *testing.T) {
	svc := NewService()
	data, err := svc.BuildSafeCSV("u_owner", "all", []PostSnapshot{
		{
			PostID:       "p1",
			AuthorUserID: "u_owner",
			Mode:         "text",
			TitleSnippet: "=HYPERLINK(\"https://evil.example\")",
		},
	})
	if err != nil {
		t.Fatalf("BuildSafeCSV error: %v", err)
	}
	out := string(data)
	if !strings.Contains(out, "'=HYPERLINK") {
		t.Fatalf("expected formula prefix to be neutralized, got %s", out)
	}
}
