package com.hendroatmoko.dawnoflegends3d;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * Persistent Player Profile, Rank, Currencies, Emblems, Skins & Claimable Rewards.
 * Saved locally on Android via SharedPreferences (100% Offline Ready!).
 */
public final class PlayerProfile {

    private static final String PREF = "dawn_of_legends_profile_v2";
    private final SharedPreferences sp;

    public String playerName;
    public String playerId;
    public int accountLevel;
    public int accountExp;
    public int bp;         // Battle Points (Gold Coins)
    public int diamonds;
    public int magicDust;
    public int rankStars;  // Total stars -> determines Warrior..Mythic
    public int highestStars;
    public int totalMatches;
    public int totalWins;
    public int totalMvps;
    public int totalTurrets;
    public int totalKills;
    public int likes;

    public String selectedEmblemId;
    public String talent0, talent1, talent2;
    public final Set<String> ownedSkins = new HashSet<>();
    public final Set<String> equippedSkins = new HashSet<>(); // skinId
    public final Set<String> claimedRewards = new HashSet<>();

    public PlayerProfile(Context ctx) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        load();
    }

    public void load() {
        playerName = sp.getString("name", "Hendro Atmoko");
        playerId = sp.getString("pid", "20260801 (8812)");
        accountLevel = sp.getInt("lvl", 12);
        accountExp = sp.getInt("exp", 40);
        bp = sp.getInt("bp", 1650);
        diamonds = sp.getInt("dia", 60);
        magicDust = sp.getInt("dust", 240);
        rankStars = sp.getInt("stars", 6);
        highestStars = sp.getInt("maxStars", 8);
        totalMatches = sp.getInt("matches", 0);
        totalWins = sp.getInt("wins", 0);
        totalMvps = sp.getInt("mvps", 0);
        totalTurrets = sp.getInt("turrets", 0);
        totalKills = sp.getInt("kills", 0);
        likes = sp.getInt("likes", 128);

        selectedEmblemId = sp.getString("emblem", "common");
        talent0 = sp.getString("t0", "t0_thrill");
        talent1 = sp.getString("t1", "t1_agility");
        talent2 = sp.getString("t2", "t2_impure");

        ownedSkins.clear();
        ownedSkins.addAll(sp.getStringSet("ownedSkins", new HashSet<>()));
        equippedSkins.clear();
        equippedSkins.addAll(sp.getStringSet("equippedSkins", new HashSet<>()));
        claimedRewards.clear();
        claimedRewards.addAll(sp.getStringSet("claimedRewards", new HashSet<>()));
    }

    public void save() {
        sp.edit()
                .putString("name", playerName)
                .putString("pid", playerId)
                .putInt("lvl", accountLevel)
                .putInt("exp", accountExp)
                .putInt("bp", bp)
                .putInt("dia", diamonds)
                .putInt("dust", magicDust)
                .putInt("stars", rankStars)
                .putInt("maxStars", highestStars)
                .putInt("matches", totalMatches)
                .putInt("wins", totalWins)
                .putInt("mvps", totalMvps)
                .putInt("turrets", totalTurrets)
                .putInt("kills", totalKills)
                .putInt("likes", likes)
                .putString("emblem", selectedEmblemId)
                .putString("t0", talent0)
                .putString("t1", talent1)
                .putString("t2", talent2)
                .putStringSet("ownedSkins", new HashSet<>(ownedSkins))
                .putStringSet("equippedSkins", new HashSet<>(equippedSkins))
                .putStringSet("claimedRewards", new HashSet<>(claimedRewards))
                .apply();
    }

    public static String getRankName(int stars) {
        if (stars >= 45) return "Mythical Glory";
        if (stars >= 32) return "Mythic";
        if (stars >= 22) return "Legend";
        if (stars >= 14) return "Epic";
        if (stars >= 8) return "Grandmaster";
        if (stars >= 4) return "Master";
        return "Elite";
    }

    public int getWinRatePct() {
        if (totalMatches <= 0) return 100;
        return Math.round((totalWins * 100f) / totalMatches);
    }

    public int getMissionProgress(String id) {
        if ("daily_login".equals(id)) return 1;
        if ("first_match".equals(id)) return totalMatches;
        if ("win_3".equals(id)) return totalWins;
        if ("turret_5".equals(id)) return totalTurrets;
        if ("mvp_2".equals(id)) return totalMvps;
        return 0;
    }

    public boolean isMissionReadyToClaim(GameDefs.RewardMissionDef m) {
        return !claimedRewards.contains(m.id) && getMissionProgress(m.id) >= m.targetVal;
    }

    public int countClaimableRewards() {
        int c = 0;
        for (GameDefs.RewardMissionDef m : GameDefs.REWARD_MISSIONS) {
            if (isMissionReadyToClaim(m)) c++;
        }
        return c;
    }

    public boolean claimMission(GameDefs.RewardMissionDef m) {
        if (!isMissionReadyToClaim(m)) return false;
        claimedRewards.add(m.id);
        bp += m.bpReward;
        diamonds += m.diamondReward;
        magicDust += m.dustReward;
        save();
        return true;
    }

    public boolean buyOrEquipSkin(GameDefs.ShopSkinDef sk) {
        if (ownedSkins.contains(sk.id)) {
            equipSkin(sk);
            return true;
        }
        if (sk.costBp > 0 && bp < sk.costBp) return false;
        if (sk.costDiamond > 0 && diamonds < sk.costDiamond) return false;
        bp -= sk.costBp;
        diamonds -= sk.costDiamond;
        ownedSkins.add(sk.id);
        equipSkin(sk);
        return true;
    }

    public void equipSkin(GameDefs.ShopSkinDef sk) {
        // Unequip any other skin for same hero
        for (GameDefs.ShopSkinDef other : GameDefs.SHOP_SKINS) {
            if (other.heroId.equals(sk.heroId)) equippedSkins.remove(other.id);
        }
        equippedSkins.add(sk.id);
        save();
    }

    public GameDefs.ShopSkinDef getEquippedSkinForHero(String heroId) {
        for (GameDefs.ShopSkinDef sk : GameDefs.SHOP_SKINS) {
            if (sk.heroId.equals(heroId) && equippedSkins.contains(sk.id)) return sk;
        }
        return null;
    }

    public GameDefs.EmblemDef getActiveEmblem() {
        for (GameDefs.EmblemDef e : GameDefs.EMBLEMS) if (e.id.equals(selectedEmblemId)) return e;
        return GameDefs.EMBLEMS[0];
    }

    public GameDefs.TalentDef getTalentById(String id) {
        for (GameDefs.TalentDef t : GameDefs.TALENTS) if (t.id.equals(id)) return t;
        return null;
    }

    /** Records finished match results and returns {bpGain, expGain, diaGain} */
    public int[] recordMatchResult(boolean isVictory, boolean isMvp, int kills, int turrets) {
        totalMatches++;
        if (isVictory) {
            totalWins++;
            rankStars++;
            if (rankStars > highestStars) highestStars = rankStars;
        } else if (rankStars > 0) {
            rankStars--;
        }
        if (isMvp) totalMvps++;
        totalKills += kills;
        totalTurrets += turrets;
        likes += isVictory ? 2 : 1;

        int bpGain = (isVictory ? 360 : 180) + (isMvp ? 120 : 0) + kills * 15;
        int expGain = (isVictory ? 180 : 95) + (isMvp ? 60 : 0);
        int diaGain = (isVictory ? 15 : 5) + (isMvp ? 5 : 0);
        int dustGain = isVictory ? 25 : 10;

        bp += bpGain;
        diamonds += diaGain;
        magicDust += dustGain;
        accountExp += expGain;
        while (accountExp >= 200) {
            accountExp -= 200;
            accountLevel++;
        }
        save();
        return new int[]{bpGain, expGain, diaGain, dustGain};
    }
}
