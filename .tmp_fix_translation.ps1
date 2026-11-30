$ErrorActionPreference = 'Stop'
$file = 'frontend/src/main/java/com/checkers/localization/AppText.java'
$text = [IO.File]::ReadAllText($file, [Text.Encoding]::UTF8)
$text = $text.Replace('import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Properties;
import java.util.ResourceBundle;
', 'import java.util.HashMap;
import java.util.List;
')
$text = $text.Replace('        Properties properties = loadBundle(language());
        String resolved = properties.getProperty(english, english);
        System.out.println("Lookup " + language().code() + " key=" + english + " value=" + resolved);
        System.out.println("Welcome keys: " + properties.stringPropertyNames().stream()
                        .filter(key -> key.startsWith("Welcome"))
                        .toList());
        return resolved;', '        Map<String, String> messages = loadBundle(language());
        return messages.getOrDefault(english, english);')
$text = $text.Replace('    private static Properties loadBundle(AppLanguage language) {
', '    private static Map<String, String> loadBundle(AppLanguage language) {
')
$text = $text.Replace('        Properties properties = new Properties();
', '        Map<String, String> messages = new HashMap<>();
')
$text = $text.Replace('            if (reader != null) {
                properties.load(reader);
                System.out.println("Loaded bundle: " + resourceName + ", size=" + properties.size());
            } else {
                System.out.println("Missing bundle: " + resourceName);
            }
        } catch (IOException e) {
            // Fallback to English properties or empty
            // e.printTrace();
        }

        return properties;', '            if (reader != null) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank() || line.startsWith("#")) {
                        continue;
                    }
                    int separator = line.indexOf(''=');
                    if (separator > 0) {
                        String key = line.substring(0, separator)
                                .replace("\\=", "=")
                                .replace("\\:", ":")
                                .replace("\\n", "\n");
                        String value = line.substring(separator + 1)
                                .replace("\\n", "\n");
                        messages.put(key, value);
                    }
                }
            }
        } catch (IOException e) {
            // English text remains as the fallback.
        }

        return messages;')
$text = $text.Replace('            // Fallback to English properties or empty
            // e.printStackTrace();
', '')
[IO.File]::WriteAllText($file, $text, [Text.UTF8Encoding]::new($false))
