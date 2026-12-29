/*
 * Copyright (C) 2015-2016 Willi Ye <williye97@gmail.com>
 *
 * This file is part of Kernel Adiutor.
 *
 * Kernel Adiutor is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Kernel Adiutor is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Kernel Adiutor.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package com.smartpack.kernelmanager.utils.other;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Created by willi on 23.07.16.
 */
public class Contributors {

    private JSONArray mContributorsJSON;

    public Contributors(String json) {
        if (json == null || json.trim().isEmpty()) {
            return;
        }
        try {
            mContributorsJSON = new JSONArray(json);
        } catch (JSONException ignored) {
        }
    }

    /**
     * Returns deduplicated non-bot contributors from the repository's recent 3-year git history,
     * ordered by descending commit count.
     */
    public static List<Contributor> getRecentContributors() {
        List<Contributor> contributors = new ArrayList<>();
        // MAdMiZ <mizdrake7@gmail.com> + Christopher Keith Irvine <Mizdrake7@gmail.com>
        contributors.add(new Contributor("mizdrake7", "MAdMiZ",
                "https://github.com/mizdrake7.png", 31));
        contributors.add(new Contributor("Gabriel2392", "Gabriel2392",
                "https://github.com/Gabriel2392.png", 13));
        contributors.add(new Contributor("itsprofessorX", "Professor",
                "https://github.com/itsprofessorX.png", 4));
        contributors.add(new Contributor("awawa42", "awawa42",
                "https://github.com/awawa42.png", 4));
        contributors.add(new Contributor("DragonEmperor9480", "DragonEmperor9480",
                "https://github.com/DragonEmperor9480.png", 1));
        return Collections.unmodifiableList(contributors);
    }

    /**
     * Merges remote GitHub contributors with local recent 3-year contributors, deduplicating by
     * case-insensitive login, enriching display names, and sorting descending by commits.
     */
    public static List<Contributor> mergeContributors(List<Contributor> remote,
                                                      List<Contributor> recent) {
        Map<String, Contributor> byLogin = new LinkedHashMap<>();
        if (recent != null) {
            for (Contributor c : recent) {
                if (c != null && c.getLogin() != null) {
                    byLogin.put(c.getLogin().toLowerCase(Locale.ROOT), c);
                }
            }
        }
        List<Contributor> merged = new ArrayList<>();
        if (remote != null) {
            for (Contributor c : remote) {
                if (c == null || c.getLogin() == null) continue;
                String key = c.getLogin().toLowerCase(Locale.ROOT);
                Contributor localMatch = byLogin.remove(key);
                if (localMatch != null) {
                    String avatar = (c.getAvatarUrl() != null && !c.getAvatarUrl().isEmpty())
                            ? c.getAvatarUrl() : localMatch.getAvatarUrl();
                    int commits = Math.max(c.getContributions(), localMatch.getContributions());
                    merged.add(new Contributor(c.getLogin(), localMatch.getDisplayName(), avatar, commits));
                } else {
                    merged.add(c);
                }
            }
        }
        merged.addAll(byLogin.values());
        Collections.sort(merged, (a, b) -> Integer.compare(b.getContributions(), a.getContributions()));
        return merged;
    }

    public List<Contributor> getContributors() {
        List<Contributor> contributors = new ArrayList<>();
        if (mContributorsJSON == null) {
            return contributors;
        }
        for (int i = 0; i < length(); i++) {
            try {
                contributors.add(new Contributor(mContributorsJSON.getJSONObject(i)));
            } catch (JSONException ignored) {
            }
        }
        return contributors;
    }

    public int length() {
        return mContributorsJSON != null ? mContributorsJSON.length() : 0;
    }

    public boolean readable() {
        return mContributorsJSON != null;
    }

    public static class Contributor {

        private final JSONObject mContributorJSON;
        private final String mLogin;
        private final String mDisplayName;
        private final String mAvatarUrl;
        private final int mContributions;

        Contributor(JSONObject object) {
            mContributorJSON = object;
            mLogin = null;
            mDisplayName = null;
            mAvatarUrl = null;
            mContributions = 0;
        }

        public Contributor(String login, String displayName, String avatarUrl, int contributions) {
            mContributorJSON = null;
            mLogin = login;
            mDisplayName = displayName;
            mAvatarUrl = avatarUrl;
            mContributions = contributions;
        }

        public int getContributions() {
            return mContributorJSON != null ? getInt() : mContributions;
        }

        public String getAvatarUrl() {
            return mContributorJSON != null ? getString("avatar_url") : mAvatarUrl;
        }

        public String getLogin() {
            return mContributorJSON != null ? getString("login") : mLogin;
        }

        public String getDisplayName() {
            if (mContributorJSON != null) {
                String name = getString("name");
                return (name != null && !name.trim().isEmpty()) ? name : getLogin();
            }
            return (mDisplayName != null && !mDisplayName.trim().isEmpty()) ? mDisplayName : mLogin;
        }

        private String getString(String key) {
            try {
                return mContributorJSON.getString(key);
            } catch (JSONException ignored) {
                return null;
            }
        }

        private int getInt() {
            try {
                return mContributorJSON.getInt("contributions");
            } catch (JSONException ignored) {
                return 0;
            }
        }

    }

}
