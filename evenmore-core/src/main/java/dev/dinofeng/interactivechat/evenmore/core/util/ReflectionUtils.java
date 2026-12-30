/*
 * This file is part of InteractiveChat-EvenMoreAddon.
 *
 * Copyright (C) 2026. DinoFeng
 * Copyright (C) 2026. Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package dev.dinofeng.interactivechat.evenmore.core.util;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared cached reflection helpers for vault and crate provider bridges.
 * Caches both resolved {@link Method} handles and misses to avoid repeated
 * {@code Class.getMethod} lookups and {@link NoSuchMethodException} overhead.
 */
public final class ReflectionUtils {

    private static final Object MISSING_SENTINEL = new Object();
    private static final Map<String, Object> METHOD_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Object> CLASS_CACHE = new ConcurrentHashMap<>();

    private ReflectionUtils() {
    }

    public static Class<?> findClass(String className) {
        if (className == null) {
            return null;
        }
        Object cached = CLASS_CACHE.get(className);
        if (cached == MISSING_SENTINEL) {
            return null;
        }
        if (cached instanceof Class<?>) {
            return (Class<?>) cached;
        }
        try {
            Class<?> clazz = Class.forName(className);
            CLASS_CACHE.put(className, clazz);
            return clazz;
        } catch (Throwable ignored) {
            CLASS_CACHE.put(className, MISSING_SENTINEL);
            return null;
        }
    }

    public static Method findMethod(Class<?> clazz, String methodName, Class<?>... paramTypes) {
        if (clazz == null || methodName == null) {
            return null;
        }
        String key = buildKey(clazz, methodName, paramTypes);
        Object cached = METHOD_CACHE.get(key);
        if (cached == MISSING_SENTINEL) {
            return null;
        }
        if (cached instanceof Method) {
            return (Method) cached;
        }
        try {
            Method method = clazz.getMethod(methodName, paramTypes);
            METHOD_CACHE.put(key, method);
            return method;
        } catch (Throwable ignored) {
            METHOD_CACHE.put(key, MISSING_SENTINEL);
            return null;
        }
    }

    public static Object invokeNoArg(Object target, String... names) {
        if (target == null) {
            return null;
        }
        Class<?> clazz = target.getClass();
        for (String name : names) {
            Method m = findMethod(clazz, name);
            if (m == null) {
                continue;
            }
            try {
                Object res = m.invoke(target);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static Object invokeOneString(Object target, String arg, String... names) {
        if (target == null) {
            return null;
        }
        Class<?> clazz = target.getClass();
        for (String name : names) {
            Method m = findMethod(clazz, name, String.class);
            if (m == null) {
                continue;
            }
            try {
                Object res = m.invoke(target, arg);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static Object invokeStaticNoArg(Class<?> clazz, String... names) {
        if (clazz == null) {
            return null;
        }
        for (String name : names) {
            Method m = findMethod(clazz, name);
            if (m == null) {
                continue;
            }
            try {
                Object res = m.invoke(null);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static ItemStack unwrapItemStack(Object candidate) {
        if (candidate == null) {
            return null;
        }
        if (candidate instanceof ItemStack) {
            ItemStack stack = (ItemStack) candidate;
            return stack.getType() == Material.AIR ? null : stack.clone();
        }
        if (candidate instanceof Collection<?>) {
            for (Object elem : (Collection<?>) candidate) {
                ItemStack unwrapped = unwrapItemStack(elem);
                if (unwrapped != null) {
                    return unwrapped;
                }
            }
            return null;
        }
        for (String methodName : new String[] {"getItemStack", "toItemStack", "asItemStack", "build", "getItem"}) {
            Method m = findMethod(candidate.getClass(), methodName);
            if (m == null) {
                continue;
            }
            try {
                Object inner = m.invoke(candidate);
                if (inner != null && inner != candidate) {
                    ItemStack unwrapped = unwrapItemStack(inner);
                    if (unwrapped != null) {
                        return unwrapped;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static ItemStack extractItemRecursive(Object obj, String... methodNames) {
        if (obj == null) {
            return null;
        }
        Class<?> clazz = obj.getClass();
        for (String methodName : methodNames) {
            Method m = findMethod(clazz, methodName);
            if (m == null) {
                continue;
            }
            try {
                Object res = m.invoke(obj);
                ItemStack unwrapped = unwrapItemStack(res);
                if (unwrapped != null) {
                    return unwrapped;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static void clearCache() {
        METHOD_CACHE.clear();
        CLASS_CACHE.clear();
    }

    private static String buildKey(Class<?> clazz, String methodName, Class<?>[] paramTypes) {
        if (paramTypes.length == 0) {
            return clazz.getName() + '#' + methodName + "()";
        }
        StringBuilder sb = new StringBuilder(clazz.getName()).append('#').append(methodName).append('(');
        for (int i = 0; i < paramTypes.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(paramTypes[i].getName());
        }
        return sb.append(')').toString();
    }

}
