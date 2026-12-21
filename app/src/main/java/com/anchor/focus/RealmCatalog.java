package com.anchor.focus;

/** Focus-funded, sequential city building campaign. One eligible completed minute = 10 Essence.
 * Each upgrade funds an actual land district / architectural tier rather than arbitrary points.
 * 13 realms x 12 districts = 156 permanent upgrades. No paywall, calendar gate or free skips.
 */
public final class RealmCatalog {
    /** Asset folder per realm, in campaign order. The single source for every renderer. */
    static final String[] ASSET_KEYS={"sakura","sol","jade","chola","emerald","lotus","arcane","moonlit","celestial","skyglass","bazaar","infinity","aether"};
    private RealmCatalog(){}
    public static final int COUNT=13, STAGES=12, POINTS_PER_MINUTE=10;
    public static final String[] NAMES={
        "Sakura Sanctuary", "Sol Dorado", "Jade Dragon Peaks", "Chola Mandalam",
        "Emerald Ziggurat", "Lotus City", "Arcane Academy", "Moonlit Labyrinth",
        "Celestial Citadels", "Skyglass Metropolis", "Astral Bazaar", "Infinity Castle",
        "Aether Crown"
    };
    public static final String[] SUBTITLES={
        "Japanese citadel, waterfalls and flowering districts",
        "Mexican-inspired sun temples and sandstone cities",
        "Chinese-inspired mountain pagodas and cliff sanctuaries",
        "South Indian-inspired temple cities and lotus tanks",
        "Jungle terraces, ancient ruins and cascading rivers",
        "A luminous lotus metropolis above sacred waters",
        "Enchanted libraries, soaring towers and magical courts",
        "Moonlit palace, circular labyrinth and reflecting pools",
        "Cloudborne kingdoms and floating citadel districts",
        "A soaring illuminated fantasy city in the clouds",
        "Mystic markets, crystal towers and star canals",
        "The kingdom beyond the stars",
        "Skyborne airship docks, golden celestial palace and waterfall cliff cities"
    };
    public static final String[] STAGE_NAMES={
        "Lay the stone avenues", "Awaken the waterways", "Plant the living gardens",
        "Open the residential quarter", "Raise the great landmark", "Illuminate the city",
        "Connect the sky bridges", "Expand the outer districts", "Fortify the skyline",
        "Construct the royal precinct", "Crown the metropolis", "Complete the eternal city"
    };
    private static final String[][] REALM_STAGE_NAMES={
        STAGE_NAMES,
        {"Pave the sun avenue","Dig the oasis","Plant desert palms","Build the artisan quarter","Raise the sun pyramid","Light the processional road","Build the open colonnades","Raise the west pyramid","Raise the east pyramid","Open the ceremonial court","Crown the sun temple","Raise the final obelisks"},
        {"Lay the mountain path","Awaken the waterfall","Plant the mountain grove","Build the lower pagoda","Raise the mountain sanctuary","Light the path","Span the ravine","Raise the eastern pagoda","Build the cliff pavilion","Climb the stone steps","Build the peak pagoda","Complete the summit shrine"},
        {"Lay the temple avenue","Build the stepped temple tank","Plant the palm grove","Build the pillared mandapams","Raise the great gopuram","Light the bronze lamps","Build the pillared corridors","Raise the central vimana","Build the subsidiary shrines","Open the ceremonial hall","Enclose the temple precinct","Complete the northern gateway"},
        {"Cut the jungle stairs","Open the waterfall pool","Restore the rainforest","Restore the terrace chambers","Raise the ancient ziggurat","Light the ruin path","Build the terrace stairways","Restore the outer temples","Plant the hanging gardens","Open the jungle pavilion","Restore the upper cascade","Complete the summit shrine"},
        {"Lay the circular stepping stones","Build the lotus pools","Plant the water gardens","Build the lakeside pavilions","Open the outer lotus petals","Light the gardens","Raise the circular platforms","Unfold the inner petals","Expand the water pavilions","Build the inner sanctuary","Raise the halo","Complete the golden lotus heart"},
        {"Lay the academy avenue","Build the reflecting pool","Plant the scholars' garden","Build the library","Raise the academy spire","Light the lantern path","Build the study pavilions","Raise the observatory","Expand the tower precinct","Build the conservatory","Raise the arcane halo","Complete the floating crystal"},
        {"Lay the moonlit approach","Build the mirror pool","Plant the night gardens","Construct the outer maze","Construct the middle maze","Light the maze approach","Construct the inner maze","Build the garden pavilions","Raise the central palace","Build the moon towers","Raise the crescent crown","Complete the moon pavilion"},
        {"Lay the sky avenue","Awaken the sky waterfalls","Plant the cloud gardens","Build the western pavilion","Raise the sky palace","Light the main avenue","Span the sky chasm","Build the eastern citadel","Raise the three sky spires","Reveal the upper island","Raise the celestial halo","Complete the highest spire"},
        {"Lay the city avenues","Build the central basin","Plant the rooftop gardens","Raise the first towers","Raise the twisted skyscraper","Light the boulevard","Build the elevated transit line","Expand the skyline","Raise the northern towers","Build the lower city","Connect the energy lines","Complete the crown antenna"},
        {"Lay the canal walks","Build the market pool","Plant the palms","Open the western stalls","Raise the bazaar palace","Light the market lanes","Open the eastern stalls","Build the observatory and boats","Build the trading pavilions","Raise the western hall","Raise the palace halo","Complete the crystal crown"},
        {"Lay the lower causeway","Awaken the violet cascade","Plant the cosmic grove","Build the lower court","Raise the great castle","Light the approach","Build the winding stairway","Raise the outer spires","Build the astral observatory","Raise the upper spires","Raise the cosmic ring","Complete the infinity crystal"},
        {"Lay the royal avenue","Awaken the sky cascades","Plant the floating gardens","Build the industrial docks","Raise the golden palace","Light the royal avenue","Span the cliff passage","Build the lower domed city","Raise the royal spires","Raise the crown tower","Raise the celestial ring","Complete the crown and airship fleet"}
    };
    public static String stageName(int realm,int stage){return REALM_STAGE_NAMES[realm][stage];}
    // Every upgrade adds a spatially meaningful district, terrace or elevated structure.
    // Not 1:1 map pixels: a small high-detail temple can cost more than a broad simple park.
    public static final int[] AREA_GAIN={800,950,1050,1200,1350,1600,1700,1950,2200,2400,2700,3150};
    public static int areaGain(int stage){if(stage<0||stage>=STAGES)throw new IllegalArgumentException();return AREA_GAIN[stage];}
    public static int developedArea(int level){int total=0;for(int s=0;s<Math.max(0,Math.min(STAGES,level));s++)total+=AREA_GAIN[s];return total;}
    public static int cost(int realm,int stage){
        if(realm<0||realm>=COUNT||stage<0||stage>=STAGES)throw new IllegalArgumentException("Unknown realm stage");
        // More land, more intricate tiers, later realms: a predictable, explainable cost function.
        int landmarkPremium=(stage>=5?250:0)+(stage>=8?250:0)+(stage>=11?250:0);
        return 400+realm*340+AREA_GAIN[stage]/3+stage*95+landmarkPremium;
    }
    public static int totalCost(){int total=0;for(int r=0;r<COUNT;r++)for(int s=0;s<STAGES;s++)total+=cost(r,s);return total;}
    public static int completedCost(int[] levels){
        int total=0;for(int r=0;r<COUNT;r++)for(int s=0;s<Math.max(0,Math.min(STAGES,levels[r]));s++)total+=cost(r,s);return total;
    }
    public static int firstIncomplete(int[] levels){for(int r=0;r<COUNT;r++)if(levels[r]<STAGES)return r;return COUNT-1;}
    public static boolean canUpgrade(int[] levels,int realm,int balance){
        if(realm<0||realm>=COUNT||levels[realm]>=STAGES)return false;
        for(int r=0;r<realm;r++)if(levels[r]!=STAGES)return false;
        return balance>=cost(realm,levels[realm]);
    }
    public static String summary(int realm,int level){return NAMES[realm]+"  ·  "+level+" / "+STAGES+" districts";}
    public static long hoursToComplete(){return (totalCost()+POINTS_PER_MINUTE*60-1)/(POINTS_PER_MINUTE*60);}
}
