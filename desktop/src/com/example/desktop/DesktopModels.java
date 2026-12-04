package com.example.desktop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure JDK data models matching Android Room & SHIORI3/desktop-snapshot schemas.
 */
public final class DesktopModels {

    private DesktopModels() {}

    public static final String APP_VERSION = "6.2.0";
    public static final int VERSION_CODE = 10;
    public static final String GITHUB_OWNER = "chi20253032";
    public static final String GITHUB_REPO = "travel-planner";

    public static final class TravelPlan {
        public int id;
        public String title = "";
        public String destinations = "";
        public String year = "2026";
        public String days = "";
        public String transport = "";
        public String accommodation = "";
        public String reservationStatus = "";
        public String memo = "";
        public String startDateString = "";
        public String homeLocation = "";
        public String syncId = UUID.randomUUID().toString();
        public long updatedAt = System.currentTimeMillis();

        public TravelPlan copy() {
            TravelPlan c = new TravelPlan();
            c.id = id;
            c.title = title;
            c.destinations = destinations;
            c.year = year;
            c.days = days;
            c.transport = transport;
            c.accommodation = accommodation;
            c.reservationStatus = reservationStatus;
            c.memo = memo;
            c.startDateString = startDateString;
            c.homeLocation = homeLocation;
            c.syncId = syncId;
            c.updatedAt = updatedAt;
            return c;
        }
    }

    public static final class TimelineItem {
        public int id;
        public int travelId;
        public int day = 1;
        public String time = "09:00";
        public String activity = "";
        public String note = "";

        public TimelineItem copy() {
            TimelineItem c = new TimelineItem();
            c.id = id;
            c.travelId = travelId;
            c.day = day;
            c.time = time;
            c.activity = activity;
            c.note = note;
            return c;
        }
    }

    public static final class ChecklistItem {
        public int id;
        public int travelId;
        public String name = "";
        public boolean isChecked = false;

        public ChecklistItem copy() {
            ChecklistItem c = new ChecklistItem();
            c.id = id;
            c.travelId = travelId;
            c.name = name;
            c.isChecked = isChecked;
            return c;
        }
    }

    public static final class FoodPlan {
        public int id;
        public int travelId;
        public int day = 1;
        public String mealType = "昼食";
        public String restaurantName = "";
        public String time = "";
        public boolean isReserved = false;
        public long cost = 0L;
        public String note = "";

        public FoodPlan copy() {
            FoodPlan c = new FoodPlan();
            c.id = id;
            c.travelId = travelId;
            c.day = day;
            c.mealType = mealType;
            c.restaurantName = restaurantName;
            c.time = time;
            c.isReserved = isReserved;
            c.cost = cost;
            c.note = note;
            return c;
        }
    }

    public static final class WishPlace {
        public int id;
        public int travelId;
        public String name = "";
        public String category = "観光";
        public String area = "";
        public int priority = 3;
        public boolean isVisited = false;
        public String note = "";

        public WishPlace copy() {
            WishPlace c = new WishPlace();
            c.id = id;
            c.travelId = travelId;
            c.name = name;
            c.category = category;
            c.area = area;
            c.priority = priority;
            c.isVisited = isVisited;
            c.note = note;
            return c;
        }
    }

    public static final class StickyNote {
        public int id;
        public int travelId;
        public String author = "";
        public String content = "";
        public String colorHex = "#FEF08A";

        public StickyNote copy() {
            StickyNote c = new StickyNote();
            c.id = id;
            c.travelId = travelId;
            c.author = author;
            c.content = content;
            c.colorHex = colorHex;
            return c;
        }
    }

    public static final class Member {
        public String code = UUID.randomUUID().toString();
        public String name = "";
        public String role = "Member";
        public String colorHex = "#4F46E5";

        public Member copy() {
            Member c = new Member();
            c.code = code;
            c.name = name;
            c.role = role;
            c.colorHex = colorHex;
            return c;
        }
    }

    public static final class TravelBudget {
        public int travelId;
        public long transportCost = 0L;
        public long accommodationCost = 0L;
        public long foodCost = 0L;
        public long souvenirCost = 0L;
        public long otherCost = 0L;

        public long total() {
            return Math.max(0L, transportCost) + Math.max(0L, accommodationCost)
                    + Math.max(0L, foodCost) + Math.max(0L, souvenirCost) + Math.max(0L, otherCost);
        }

        public TravelBudget copy() {
            TravelBudget c = new TravelBudget();
            c.travelId = travelId;
            c.transportCost = transportCost;
            c.accommodationCost = accommodationCost;
            c.foodCost = foodCost;
            c.souvenirCost = souvenirCost;
            c.otherCost = otherCost;
            return c;
        }
    }

    public static final class ExpenseRecord {
        public int id;
        public int travelId;
        public String title = "";
        public long amount = 0L;
        public String paidByMember = "";
        public String splitForMembers = "All";
        public String category = "Dining";
        public String date = "";

        public ExpenseRecord copy() {
            ExpenseRecord c = new ExpenseRecord();
            c.id = id;
            c.travelId = travelId;
            c.title = title;
            c.amount = amount;
            c.paidByMember = paidByMember;
            c.splitForMembers = splitForMembers;
            c.category = category;
            c.date = date;
            return c;
        }
    }

    public static final class SettlementPayment {
        public final String fromMember;
        public final String toMember;
        public final long amount;

        public SettlementPayment(String fromMember, String toMember, long amount) {
            this.fromMember = fromMember;
            this.toMember = toMember;
            this.amount = amount;
        }
    }

    public static final class SettlementSummary {
        public long totalExpense = 0L;
        public Map<String, Long> memberPaidMap = new LinkedHashMap<>();
        public Map<String, Long> memberTargetMap = new LinkedHashMap<>();
        public Map<String, Long> memberBalanceMap = new LinkedHashMap<>();
        public List<SettlementPayment> payments = new ArrayList<>();
    }

    public static final class TripAlert {
        public final String id;
        public final boolean actionRequired;
        public final String message;

        public TripAlert(String id, boolean actionRequired, String message) {
            this.id = id;
            this.actionRequired = actionRequired;
            this.message = message;
        }
    }

    public static final class HealthReport {
        public int score = 100;
        public String grade = "S";
        public String summary = "";
        public int packingPercent = 0;
        public int packedCount = 0;
        public int totalPacking = 0;
        public long plannedBudget = 0L;
        public long actualSpent = 0L;
        public boolean overBudget = false;
        public boolean sortedChronologically = true;
        public int overlapCount = 0;
        public List<TripAlert> alerts = new ArrayList<>();
    }

    public static final class TripBundle {
        public int version = 3;
        public TravelPlan plan = new TravelPlan();
        public List<TimelineItem> timeline = new ArrayList<>();
        public List<ChecklistItem> checklist = new ArrayList<>();
        public List<FoodPlan> foodPlans = new ArrayList<>();
        public List<WishPlace> wishPlaces = new ArrayList<>();
        public List<StickyNote> stickyNotes = new ArrayList<>();
        public TravelBudget budget = new TravelBudget();
        public List<ExpenseRecord> expenses = new ArrayList<>();

        public TripBundle deepCopy() {
            TripBundle copy = new TripBundle();
            copy.version = version;
            copy.plan = plan.copy();
            for (TimelineItem t : timeline) copy.timeline.add(t.copy());
            for (ChecklistItem c : checklist) copy.checklist.add(c.copy());
            for (FoodPlan f : foodPlans) copy.foodPlans.add(f.copy());
            for (WishPlace w : wishPlaces) copy.wishPlaces.add(w.copy());
            for (StickyNote s : stickyNotes) copy.stickyNotes.add(s.copy());
            copy.budget = budget != null ? budget.copy() : new TravelBudget();
            for (ExpenseRecord e : expenses) copy.expenses.add(e.copy());
            return copy;
        }
    }

    public static final class AppState {
        public String languageCode = "system";
        public String themeId = "OCEAN_TWILIGHT";
        public boolean darkMode = false;
        public String androidLanUrl = "http://192.168.1.100:8080";
        public int activeTripId = 1;
        public List<Member> members = new ArrayList<>();
        public List<TripBundle> trips = new ArrayList<>();
    }

    public static final class DesktopSnapshot {
        public String versionName = "";
        public int versionCode = 0;
        public int dataRevision = 0;
        public String serverUrl = "";
        public String languageCode = "en";
        public int activeTravelId = 0;
        public String shareCode = "";
        public List<Member> members = new ArrayList<>();
        public List<TripBundle> bundles = new ArrayList<>();
        public HealthReport activeHealth = new HealthReport();
    }

    public static final class GitHubReleaseInfo {
        public String tagName = "";
        public String versionName = "";
        public String htmlUrl = "";
        public String releaseNotes = "";
        public String winInstallerName = "";
        public String winInstallerUrl = "";
        public long winInstallerSize = 0L;
        public String androidApkName = "";
        public String androidApkUrl = "";
        public long androidApkSize = 0L;
    }
}
