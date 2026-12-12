package com.galaxycheck.app;

import java.util.ArrayList;

/** Shared list of findings. Automatic checks and guided tests both write here. */
final class Results {
    static final int BAD = 0, WARN = 1, OK = 2, INFO = 3;

    static final class F {
        final String key, title, detail;
        final int level;
        F(String key, int level, String title, String detail) {
            this.key = key; this.level = level; this.title = title; this.detail = detail;
        }
    }

    static final ArrayList<F> list = new ArrayList<>();

    static synchronized void add(String key, int level, String title, String detail) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).key.equals(key)) { list.set(i, new F(key, level, title, detail)); return; }
        }
        list.add(new F(key, level, title, detail));
    }

    static synchronized void removePrefix(String prefix) {
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).key.startsWith(prefix)) list.remove(i);
        }
    }

    static synchronized int count(int level) {
        int n = 0;
        for (F f : list) if (f.level == level) n++;
        return n;
    }
}
