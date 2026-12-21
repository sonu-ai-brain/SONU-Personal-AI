const normalize = value => String(value || '').normalize('NFKC').toLocaleLowerCase();

// Planning a goal is not permission to persist a task or reminder.
export function hasTaskCreationConsent(prompt) {
  const text = normalize(prompt).trim();
  if (!text) return false;
  return /(?:কাজ|টাস্ক|রিমাইন্ডার|স্মরণ করানো).{0,35}(?:তালিকায়|তালিকায়|লিস্টে|যোগ|রাখ|তৈরি|সেট|সংরক্ষণ)|(?:তালিকায়|তালিকায়|লিস্টে).{0,25}(?:যোগ|রাখ)|(?:যোগ|রাখ|তৈরি|সেট|সংরক্ষণ).{0,25}(?:কাজ|টাস্ক|রিমাইন্ডার)|মনে করিয়ে দাও|মনে করিয়ে দাও|রিমাইন্ডার দাও|add (?:a )?task|add (?:a )?reminder|set (?:a )?reminder|save (?:this|it) as (?:a )?task|put (?:this|it) in my task list/i.test(text);
}
