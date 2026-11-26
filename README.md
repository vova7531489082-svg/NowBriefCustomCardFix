# Now Brief PCC Fix (LSPosed Module)

Модуль для LSPosed, который:
1. В `android` (`system_server`) хукает `validateAssociationAllowed` / `isAllowedPackage` для `com.samsung.android.smartsuggestions`.
2. В `com.samsung.android.smartsuggestions` глушит краш `ActivityOptions.setOverrideTaskTransition` и фиксирует флаги `custom_cards_agreement_*` и `contents_custom_card` в `true`.

## Как получить готовый APK за 2 минуты прямо с телефона (GitHub Actions)
1. Создай новый репозиторий на GitHub.
2. Загрузи туда содержимое этого ZIP-архива (обязательно сохрани папку `.github/workflows/build.yml`).
3. Перейди во вкладку **Actions** -> выбери **Build NowBriefPccFix APK** -> дождись зелёной галочки.
4. Скачай артефакт **NowBriefPccFix-APK** — внутри будет готовый подписанный `.apk`.

## Установка в LSPosed
1. Установи скачанный APK.
2. Открой LSPosed -> Модули -> **Now Brief PCC Fix** -> включи.
3. Отметь галочки в списке приложений:
   - **Система Android (`android`)**
   - **`com.samsung.android.smartsuggestions`**
4. Перезагрузи телефон.
