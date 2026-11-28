/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils;

import meteordevelopment.meteorclient.addons.AddonManager;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.File;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Reflection based {@code @PreInit}/{@code @PostInit} task runner.
 *
 * <p>The original implementation used {@code org.reflections}, which cannot scan the
 * {@code union:} URLs used by ModLauncher/NeoForge (it tries to open them as a regular
 * file and fails with {@code NoSuchFileException: /}). As a result no init tasks were
 * ever discovered. This implementation enumerates class names directly from the
 * classpath (dev directories / plain jars) and from the mod files known to NeoForge.</p>
 */
public class ReflectInit {
    private static final List<String> packages = new ArrayList<>();
    private static final Map<String, Set<String>> classNames = new HashMap<>();

    private ReflectInit() {
    }

    public static void registerPackages() {
        packages.clear();
        classNames.clear();

        for (MeteorAddon addon : AddonManager.ADDONS) {
            try {
                add(addon);
            } catch (AbstractMethodError e) {
                throw new RuntimeException("Addon \"%s\" is too old and cannot be ran.".formatted(addon.name), e);
            }
        }
    }

    private static void add(MeteorAddon addon) {
        String pkg = addon.getPackage();
        if (pkg == null || pkg.isBlank()) return;
        packages.add(pkg);
    }

    public static void init(Class<? extends Annotation> annotation) {
        for (String pkg : packages) {
            Set<Method> initTasks = findMethods(pkg, annotation);
            if (initTasks.isEmpty()) continue;

            Map<Class<?>, List<Method>> byClass = initTasks.stream().collect(Collectors.groupingBy(Method::getDeclaringClass));
            Set<Method> left = new HashSet<>(initTasks);

            for (Method m; (m = left.stream().findAny().orElse(null)) != null; ) {
                reflectInit(m, annotation, left, byClass);
            }
        }
    }

    private static <T extends Annotation> void reflectInit(Method task, Class<T> annotation, Set<Method> left, Map<Class<?>, List<Method>> byClass) {
        left.remove(task);

        for (Class<?> clazz : getDependencies(task, annotation)) {
            for (Method m : byClass.getOrDefault(clazz, Collections.emptyList())) {
                if (left.contains(m)) {
                    reflectInit(m, annotation, left, byClass);
                }
            }
        }

        try {
            task.invoke(null);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Error running @%s task '%s.%s'".formatted(annotation.getSimpleName(), task.getDeclaringClass().getSimpleName(), task.getName()), e);
        } catch (NullPointerException e) {
            throw new RuntimeException("Method \"%s\" using Init annotations from non-static context".formatted(task.getName()), e);
        }
    }

    private static <T extends Annotation> Class<?>[] getDependencies(Method task, Class<T> annotation) {
        T init = task.getAnnotation(annotation);

        return switch (init) {
            case PreInit pre -> pre.dependencies();
            case PostInit post -> post.dependencies();
            default -> new Class<?>[]{};
        };
    }

    private static Set<Method> findMethods(String pkg, Class<? extends Annotation> annotation) {
        Set<Method> methods = new LinkedHashSet<>();
        ClassLoader loader = ReflectInit.class.getClassLoader();
        String prefix = pkg + ".";

        for (String className : getClassNames(pkg)) {
            if (!className.startsWith(prefix)) continue;

            Class<?> cls;
            try {
                cls = Class.forName(className, false, loader);
            } catch (Throwable ignored) {
                // Class has optional dependencies that are not present (e.g. baritone).
                continue;
            }

            Method[] declared;
            try {
                declared = cls.getDeclaredMethods();
            } catch (Throwable ignored) {
                continue;
            }

            for (Method method : declared) {
                try {
                    if (method.isAnnotationPresent(annotation)) methods.add(method);
                } catch (Throwable ignored) {
                    // Ignore methods with unresolvable signatures.
                }
            }
        }

        return methods;
    }

    private static Set<String> getClassNames(String pkg) {
        return classNames.computeIfAbsent(pkg, ReflectInit::scanClassNames);
    }

    private static Set<String> scanClassNames(String pkg) {
        Set<String> names = new LinkedHashSet<>();
        String path = pkg.replace('.', '/');
        ClassLoader loader = ReflectInit.class.getClassLoader();

        // Dev environment / plain classpath entries.
        try {
            Enumeration<URL> urls = loader.getResources(path);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                String protocol = url.getProtocol();

                if ("file".equals(protocol)) {
                    collectFromDirectory(new File(url.toURI()), pkg, names);
                } else if ("jar".equals(protocol)) {
                    String spec = url.getPath();
                    int separator = spec.indexOf("!/");
                    if (separator >= 0) {
                        collectFromJar(new File(new java.net.URI(spec.substring(0, separator))), pkg, names);
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // Production: ModLauncher exposes mods through union: URLs which cannot be opened
        // directly, but NeoForge knows the real path of every mod file.
        try {
            for (IModFileInfo fileInfo : ModList.get().getModFiles()) {
                IModFile file = fileInfo.getFile();
                if (file == null) continue;

                Path jar = file.getFilePath();
                if (jar == null) continue;

                collectFromJar(jar.toFile(), pkg, names);
            }
        } catch (Throwable ignored) {
        }

        return names;
    }

    private static void collectFromJar(File file, String pkg, Set<String> names) {
        if (file == null || !file.isFile()) return;

        String prefix = pkg.replace('.', '/') + "/";

        try (JarFile jar = new JarFile(file)) {
            Enumeration<JarEntry> entries = jar.entries();

            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (!name.startsWith(prefix) || !name.endsWith(".class")) continue;
                if (name.endsWith("module-info.class") || name.endsWith("package-info.class")) continue;

                names.add(name.substring(0, name.length() - ".class".length()).replace('/', '.'));
            }
        } catch (IOException ignored) {
        }
    }

    private static void collectFromDirectory(File directory, String pkg, Set<String> names) {
        if (directory == null || !directory.isDirectory()) return;

        Path root = directory.toPath();

        try (Stream<Path> files = Files.walk(root)) {
            files.filter(file -> file.toString().endsWith(".class")).forEach(file -> {
                String relative = root.relativize(file).toString().replace(File.separatorChar, '/');
                if (relative.endsWith("module-info.class") || relative.endsWith("package-info.class")) return;

                names.add(pkg + "." + relative.substring(0, relative.length() - ".class".length()).replace('/', '.'));
            });
        } catch (IOException ignored) {
        }
    }
}
