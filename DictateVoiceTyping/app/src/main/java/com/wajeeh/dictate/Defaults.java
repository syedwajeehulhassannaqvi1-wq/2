package com.wajeeh.dictate;

/** Small starter lists. They are used ONLY when the TXT file of a language is missing or empty (the file is then created with these words). Your existing big files are never touched. */
final class Defaults {
    private Defaults() {}

    static final String URDU = """
# Urdu + English dictionary
# Format: urdu spelling=English word   (lines starting with # are ignored)
# The word after the = sign can also be Urdu, so a wrong Urdu word is fixed with the right Urdu word:
#   urdu wrong spelling=urdu correct word
# Several wrong spellings of one word can be written in one line, separated by | :
#   wrong one|wrong two=correct word
# Add your own words at the end of the file or use "add word to dictionary".
واٹس ایپ=WhatsApp
واٹس اپ=WhatsApp
وٹس ایپ=WhatsApp
وٹس اپ=WhatsApp
فیس بک=Facebook
یوٹیوب=YouTube
گوگل=Google
گوگل کروم=Google Chrome
انسٹاگرام=Instagram
ٹیلیگرام=Telegram
جی میل=Gmail
جی میل ڈاٹ کام=gmail.com
پلے اسٹور=Play Store
اینڈرائیڈ=Android
آئی فون=iPhone
چیٹ جی پی ٹی=ChatGPT
کلاڈ=Claude
جیمنی=Gemini
ٹاک بیک=TalkBack
اسکرین ریڈر=screen reader
موبائل=mobile
فون=phone
کمپیوٹر=computer
لیپ ٹاپ=laptop
کی بورڈ=keyboard
اسکرین=screen
بیٹری=battery
چارجر=charger
ہیڈ فون=headphones
وائی فائی=WiFi
بلوٹوتھ=Bluetooth
انٹرنیٹ=internet
ایپ=app
ایپس=apps
ایپلیکیشن=application
اپڈیٹ=update
اپ ڈیٹ=update
انسٹال=install
ڈاؤن لوڈ=download
آن لائن=online
پاس ورڈ=password
اکاؤنٹ=account
سیٹنگ=settings
سیٹنگز=settings
نوٹیفکیشن=notification
فائل=file
فولڈر=folder
لنک=link
شیئر=share
کاپی=copy
پیسٹ=paste
ڈیلیٹ=delete
سیو=save
میسج=message
چیٹ=chat
گروپ=group
ویڈیو=video
آڈیو=audio
کال=call
نمبر=number
اوکے=OK
ہیلو=hello
تھینک یو=thank you
سوری=sorry
پلیز=please
ای میل=email
ایمیل=email
""";

    static final String HINDI = """
# Hindi + English dictionary
# Format: hindi spelling=English word   (lines starting with # are ignored)
# Add your own words at the end of the file or use "add word to dictionary".
व्हाट्सएप=WhatsApp
व्हाट्सऐप=WhatsApp
वाट्सएप=WhatsApp
वॉट्सएप=WhatsApp
फेसबुक=Facebook
यूट्यूब=YouTube
गूगल=Google
गूगल क्रोम=Google Chrome
इंस्टाग्राम=Instagram
टेलीग्राम=Telegram
जीमेल=Gmail
प्ले स्टोर=Play Store
एंड्रॉइड=Android
आईफोन=iPhone
चैट जीपीटी=ChatGPT
क्लॉड=Claude
जेमिनी=Gemini
टॉकबैक=TalkBack
स्क्रीन रीडर=screen reader
मोबाइल=mobile
फोन=phone
कंप्यूटर=computer
लैपटॉप=laptop
कीबोर्ड=keyboard
स्क्रीन=screen
बैटरी=battery
चार्जर=charger
हेडफोन=headphones
वाईफाई=WiFi
ब्लूटूथ=Bluetooth
इंटरनेट=internet
ऐप=app
ऐप्स=apps
एप्लिकेशन=application
अपडेट=update
इंस्टॉल=install
डाउनलोड=download
ऑनलाइन=online
पासवर्ड=password
अकाउंट=account
सेटिंग=settings
सेटिंग्स=settings
नोटिफिकेशन=notification
फाइल=file
फोल्डर=folder
लिंक=link
शेयर=share
कॉपी=copy
पेस्ट=paste
डिलीट=delete
सेव=save
मैसेज=message
चैट=chat
ग्रुप=group
वीडियो=video
ऑडियो=audio
कॉल=call
नंबर=number
ओके=OK
हेलो=hello
थैंक यू=thank you
सॉरी=sorry
प्लीज=please
ईमेल=email
""";

    static final String ENGLISH = """
# English dictionary
# Format: spoken or misheard word=correct word   (lines starting with # are ignored)
# Capital letters are ignored when matching. Add your own corrections at the end of the file.
whatsapp=WhatsApp
whats app=WhatsApp
youtube=YouTube
you tube=YouTube
facebook=Facebook
face book=Facebook
instagram=Instagram
telegram=Telegram
gmail=Gmail
g mail=Gmail
google=Google
chatgpt=ChatGPT
chat gpt=ChatGPT
claude=Claude
gemini=Gemini
iphone=iPhone
android=Android
wifi=WiFi
wi fi=WiFi
bluetooth=Bluetooth
talkback=TalkBack
talk back=TalkBack
nvda=NVDA
jieshuo=Jieshuo
pdf=PDF
url=URL
apk=APK
api=API
ok=OK
dont=don't
cant=can't
wont=won't
isnt=isn't
didnt=didn't
doesnt=doesn't
wasnt=wasn't
couldnt=couldn't
shouldnt=shouldn't
wouldnt=wouldn't
thats=that's
im=I'm
ive=I've
""";

    static final String EMOJI = """
# Emoji dictionary (used together with the dictionary of Urdu + English, Hindi + English and English)
# Format: spoken words=emoji   (lines starting with # are ignored)
# Several spoken spellings of one emoji can be written in one line, separated by | :
#   smile emoji|smiley emoji=\uD83D\uDE00
# The words can be in English, Urdu or Hindi. You can replace this file with your own emoji TXT file
# (Import emoji file button in the app, or copy it into this folder and choose it in the app).
smile emoji=\uD83D\uDE00
laugh emoji=\uD83D\uDE02
heart emoji=\u2764\uFE0F
thumbs up emoji=\uD83D\uDC4D
crying emoji=\uD83D\uDE22
prayer emoji=\uD83E\uDD32
thank you emoji=\uD83D\uDE4F
wave emoji=\uD83D\uDC4B
clap emoji=\uD83D\uDC4F
fire emoji=\uD83D\uDD25
tick emoji=\u2705
cross emoji=\u274C
rose emoji=\uD83C\uDF39
\u0633\u0645\u0627\u0626\u0644 \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDE00
\u06C1\u0646\u0633\u06CC \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDE02
\u06C1\u0627\u0631\u0679 \u0627\u06CC\u0645\u0648\u062C\u06CC=\u2764\uFE0F
\u062A\u06BE\u0645\u0628\u0632 \u0627\u067E \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDC4D
\u0631\u0648\u0646\u06D2 \u0648\u0627\u0644\u0627 \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDE22
\u062F\u0639\u0627 \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83E\uDD32
\u0634\u06A9\u0631\u06CC\u06C1 \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDE4F
\u0633\u0644\u0627\u0645 \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDC4B
\u062A\u0627\u0644\u06CC\u0627\u06BA \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDC4F
\u0622\u06AF \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83D\uDD25
\u0679\u06A9 \u0627\u06CC\u0645\u0648\u062C\u06CC=\u2705
\u06A9\u0631\u0627\u0633 \u0627\u06CC\u0645\u0648\u062C\u06CC=\u274C
\u06AF\u0644\u0627\u0628 \u0627\u06CC\u0645\u0648\u062C\u06CC=\uD83C\uDF39
\u0938\u094D\u092E\u093E\u0907\u0932 \u0907\u092E\u094B\u091C\u0940=\uD83D\uDE00
\u0939\u0902\u0938\u0940 \u0907\u092E\u094B\u091C\u0940=\uD83D\uDE02
\u0939\u093E\u0930\u094D\u091F \u0907\u092E\u094B\u091C\u0940=\u2764\uFE0F
\u0925\u0902\u092C\u094D\u0938 \u0905\u092A \u0907\u092E\u094B\u091C\u0940=\uD83D\uDC4D
\u0930\u094B\u0928\u0947 \u0935\u093E\u0932\u093E \u0907\u092E\u094B\u091C\u0940=\uD83D\uDE22
\u0926\u0941\u0906 \u0907\u092E\u094B\u091C\u0940=\uD83E\uDD32
\u0936\u0941\u0915\u094D\u0930\u093F\u092F\u093E \u0907\u092E\u094B\u091C\u0940=\uD83D\uDE4F
\u0928\u092E\u0938\u094D\u0924\u0947 \u0907\u092E\u094B\u091C\u0940=\uD83D\uDC4B
\u0924\u093E\u0932\u093F\u092F\u093E\u0902 \u0907\u092E\u094B\u091C\u0940=\uD83D\uDC4F
\u0906\u0917 \u0907\u092E\u094B\u091C\u0940=\uD83D\uDD25
\u091F\u093F\u0915 \u0907\u092E\u094B\u091C\u0940=\u2705
\u0915\u094D\u0930\u0949\u0938 \u0907\u092E\u094B\u091C\u0940=\u274C
\u0917\u0941\u0932\u093E\u092C \u0907\u092E\u094B\u091C\u0940=\uD83C\uDF39
""";

    static final String URDU_PURE = """
# Pure Urdu dictionary (used together with the Urdu + English dictionary and the emoji file, only in the Urdu + English mode)
# Format: wrong urdu spelling=correct urdu word   (lines starting with # are ignored)
# Several wrong spellings of one word can be written in one line, separated by | :
#   wrong one|wrong two=correct word
# English words are NOT written here: they go in the Urdu + English file. If the same spoken word is in both
# files, the Urdu + English file wins.
\u0627\u0646\u0634\u0627\u0621\u0627\u0644\u0644\u06C1|\u0627\u0646\u0634\u0627\u0627\u0644\u0644\u06C1|\u0627\u0646\u0634\u0627\u0644\u0644\u06C1=\u0627\u0646 \u0634\u0627\u0621 \u0627\u0644\u0644\u06C1
\u0645\u0627\u0634\u0627\u0621\u0627\u0644\u0644\u06C1|\u0645\u0627\u0634\u0627\u0627\u0644\u0644\u06C1|\u0645\u0627\u0634\u0627\u0644\u0644\u06C1=\u0645\u0627\u0634\u0627\u0621 \u0627\u0644\u0644\u06C1
\u062C\u0632\u0627\u06A9\u0627\u0644\u0644\u06C1|\u062C\u0632\u0627\u06A9 \u0627\u0644\u0644\u06C1=\u062C\u0632\u0627\u06A9 \u0627\u0644\u0644\u06C1
\u0627\u0644\u062D\u0645\u062F\u0644\u0644\u06C1|\u0627\u0644\u062D\u0645\u062F \u0644\u0644\u06C1=\u0627\u0644\u062D\u0645\u062F \u0644\u0644\u06C1
\u0633\u0628\u062D\u0627\u0646\u0627\u0644\u0644\u06C1|\u0633\u0628\u062D\u0627\u0646 \u0627\u0644\u0644\u06C1=\u0633\u0628\u062D\u0627\u0646 \u0627\u0644\u0644\u06C1
""";
}
