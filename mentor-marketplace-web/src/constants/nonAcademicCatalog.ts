/**
 * Single source of truth for non-academic categories, subcategories, and goals.
 * Keep IDs in sync with backend MentorTrack.NON_ACADEMIC_CATEGORIES.
 */
import type { LucideIcon } from "lucide-react";
import {
  Camera,
  ChefHat,
  Cookie,
  Drama,
  Dumbbell,
  Flower2,
  Hammer,
  HandMetal,
  Languages,
  MessageCircle,
  Music,
  Palette,
  Shirt,
  Sparkles,
  TrendingUp,
  Trophy,
} from "lucide-react";

export type NonAcademicSubcategory = {
  id: string;
  label: string;
};

export type NonAcademicGoal = {
  id: string;
  label: string;
};

export type NonAcademicCategory = {
  id: string;
  label: string;
  hint: string;
  icon: LucideIcon;
  /** Shown under Money & Investing — educational framing only */
  disclaimer?: string;
  subcategories: NonAcademicSubcategory[];
  goals: NonAcademicGoal[];
};

function other(label = "Other"): NonAcademicSubcategory {
  return { id: "other", label };
}

export const NON_ACADEMIC_LEVELS = [
  { id: "complete-beginner", label: "Complete beginner", emoji: "🌱" },
  { id: "tried-a-little", label: "I've tried a little", emoji: "🙂" },
  { id: "comfortable-basics", label: "Comfortable with the basics", emoji: "💪" },
  { id: "level-up", label: "Looking to level up", emoji: "🔥" },
] as const;

export type NonAcademicLevelId = (typeof NON_ACADEMIC_LEVELS)[number]["id"];

export const NON_ACADEMIC_LEARNING_PREFERENCES = [
  { id: "one-on-one", label: "1:1" },
  { id: "structured", label: "Structured sessions" },
  { id: "hands-on", label: "Hands-on / practical" },
  { id: "casual", label: "Casual / flexible" },
  { id: "project-based", label: "Project-based" },
  { id: "not-sure", label: "Not sure yet" },
] as const;

export type NonAcademicPreferenceId =
  (typeof NON_ACADEMIC_LEARNING_PREFERENCES)[number]["id"];

/** Legacy IDs still treated as non-academic for existing mentor profiles. */
export const LEGACY_NON_ACADEMIC_CATEGORY_IDS = [
  "coding",
  "fitness",
  "art",
] as const;

export const NON_ACADEMIC_CATEGORIES: NonAcademicCategory[] = [
  {
    id: "money-investing",
    label: "Money & Investing",
    hint: "Learn how money & markets work",
    icon: TrendingUp,
    disclaimer:
      "Educational mentorship only — not financial advice, product recommendations, or guaranteed returns.",
    subcategories: [
      { id: "personal-finance", label: "Personal Finance" },
      { id: "stocks", label: "Stocks" },
      { id: "mutual-funds", label: "Mutual Funds" },
      { id: "etfs", label: "ETFs" },
      { id: "bonds", label: "Bonds" },
      { id: "portfolio-basics", label: "Portfolio Basics" },
      { id: "investing-basics", label: "Investing Basics" },
      { id: "trading", label: "Trading" },
      { id: "options-derivatives", label: "Options & Derivatives" },
      other("Other Investing / Instruments"),
    ],
    goals: [
      { id: "understand-basics", label: "Understand investing basics" },
      { id: "understand-stocks", label: "Understand stocks" },
      { id: "understand-mutual-funds", label: "Understand mutual funds" },
      { id: "portfolio-basics", label: "Learn portfolio basics" },
      { id: "understand-risk", label: "Understand risk" },
      { id: "money-confidence", label: "Become more confident managing my money" },
    ],
  },
  {
    id: "makeup-beauty",
    label: "Makeup & Beauty",
    hint: "Everyday looks to special occasions",
    icon: Sparkles,
    subcategories: [
      { id: "everyday-makeup", label: "Everyday Makeup" },
      { id: "party-occasion-makeup", label: "Party / Occasion Makeup" },
      { id: "bridal-makeup", label: "Bridal Makeup" },
      { id: "skin-prep", label: "Skin Prep" },
      { id: "hair-styling", label: "Hair Styling" },
      { id: "grooming", label: "Grooming" },
      { id: "beauty-basics", label: "Beauty Basics" },
      other(),
    ],
    goals: [
      { id: "everyday-makeup", label: "Learn everyday makeup" },
      { id: "occasion-makeup", label: "Learn occasion makeup" },
      { id: "bridal-makeup", label: "Learn bridal makeup" },
      { id: "improve-technique", label: "Improve technique" },
      { id: "build-confidence", label: "Build confidence" },
    ],
  },
  {
    id: "dance",
    label: "Dance",
    hint: "Styles, choreography & performance",
    icon: HandMetal,
    subcategories: [
      { id: "bollywood", label: "Bollywood" },
      { id: "hip-hop", label: "Hip-Hop" },
      { id: "contemporary", label: "Contemporary" },
      { id: "classical", label: "Classical" },
      { id: "salsa", label: "Salsa" },
      { id: "freestyle", label: "Freestyle" },
      { id: "wedding-dance", label: "Wedding Dance" },
      other(),
    ],
    goals: [
      { id: "from-scratch", label: "Learn from scratch" },
      { id: "choreography", label: "Learn choreography" },
      { id: "improve-technique", label: "Improve technique" },
      { id: "performance", label: "Prepare for a performance" },
      { id: "wedding", label: "Prepare for a wedding" },
    ],
  },
  {
    id: "cooking",
    label: "Cooking",
    hint: "Everyday meals to new cuisines",
    icon: ChefHat,
    subcategories: [
      { id: "everyday-cooking", label: "Everyday Cooking" },
      { id: "indian-cooking", label: "Indian Cooking" },
      { id: "regional-indian", label: "Regional Indian" },
      { id: "gourmet-cooking", label: "Gourmet Cooking" },
      { id: "international-cuisine", label: "International Cuisine" },
      { id: "healthy-cooking", label: "Healthy Cooking" },
      { id: "beginner-cooking", label: "Beginner Cooking" },
      other(),
    ],
    goals: [
      { id: "everyday-meals", label: "Cook better everyday meals" },
      { id: "new-cuisine", label: "Learn a new cuisine" },
      { id: "cook-for-others", label: "Cook confidently for others" },
      { id: "signature-dishes", label: "Master a few signature dishes" },
    ],
  },
  {
    id: "baking",
    label: "Baking",
    hint: "Cakes, breads & desserts",
    icon: Cookie,
    subcategories: [
      { id: "cakes", label: "Cakes" },
      { id: "cookies", label: "Cookies" },
      { id: "breads", label: "Breads" },
      { id: "pastry", label: "Pastry" },
      { id: "desserts", label: "Desserts" },
      { id: "eggless-baking", label: "Eggless Baking" },
      { id: "custom-celebration", label: "Custom / Celebration Baking" },
      other(),
    ],
    goals: [
      { id: "bake-basics", label: "Learn baking basics" },
      { id: "celebration-cakes", label: "Bake celebration cakes" },
      { id: "breads", label: "Make breads at home" },
      { id: "improve-technique", label: "Improve technique" },
      { id: "share-bake", label: "Bake confidently for others" },
    ],
  },
  {
    id: "fitness",
    label: "Fitness & Wellness",
    hint: "Strength, yoga & movement",
    icon: Dumbbell,
    subcategories: [
      { id: "strength-training", label: "Strength Training" },
      { id: "home-workouts", label: "Home Workouts" },
      { id: "yoga", label: "Yoga" },
      { id: "mobility", label: "Mobility" },
      { id: "running", label: "Running" },
      { id: "general-fitness", label: "General Fitness" },
      { id: "fitness-beginners", label: "Fitness for Beginners" },
      other(),
    ],
    goals: [
      { id: "get-started", label: "Get started with fitness" },
      { id: "build-strength", label: "Build strength" },
      { id: "stay-consistent", label: "Stay consistent with workouts" },
      { id: "flexibility", label: "Improve flexibility & mobility" },
      { id: "home-routine", label: "Build a home workout routine" },
    ],
  },
  {
    id: "music",
    label: "Music",
    hint: "Singing, instruments & production",
    icon: Music,
    subcategories: [
      { id: "singing", label: "Singing" },
      { id: "guitar", label: "Guitar" },
      { id: "piano-keyboard", label: "Piano / Keyboard" },
      { id: "drums", label: "Drums" },
      { id: "music-production", label: "Music Production" },
      { id: "songwriting", label: "Songwriting" },
      { id: "music-theory", label: "Music Theory" },
      other(),
    ],
    goals: [
      { id: "from-scratch", label: "Learn from scratch" },
      { id: "improve-technique", label: "Improve technique" },
      { id: "learn-songs", label: "Learn songs I love" },
      { id: "perform", label: "Prepare for a performance" },
      { id: "create-music", label: "Create my own music" },
    ],
  },
  {
    id: "photography-video",
    label: "Photography & Video",
    hint: "Photos, reels & editing",
    icon: Camera,
    subcategories: [
      { id: "mobile-photography", label: "Mobile Photography" },
      { id: "portrait-photography", label: "Portrait Photography" },
      { id: "street-photography", label: "Street Photography" },
      { id: "food-photography", label: "Food Photography" },
      { id: "travel-photography", label: "Travel Photography" },
      { id: "videography", label: "Videography" },
      { id: "video-editing", label: "Video Editing" },
      { id: "reels-short-form", label: "Reels / Short-form Video" },
      other(),
    ],
    goals: [
      { id: "better-photos", label: "Take better photos" },
      { id: "manual-settings", label: "Learn manual camera settings" },
      { id: "portfolio", label: "Build a portfolio" },
      { id: "portrait", label: "Learn portrait photography" },
      { id: "better-content", label: "Create better content" },
    ],
  },
  {
    id: "art",
    label: "Art & Illustration",
    hint: "Sketching, painting & digital",
    icon: Palette,
    subcategories: [
      { id: "sketching", label: "Sketching" },
      { id: "painting", label: "Painting" },
      { id: "digital-art", label: "Digital Art" },
      { id: "illustration", label: "Illustration" },
      { id: "calligraphy", label: "Calligraphy" },
      { id: "watercolor", label: "Watercolor" },
      other(),
    ],
    goals: [
      { id: "from-scratch", label: "Learn from scratch" },
      { id: "improve-technique", label: "Improve technique" },
      { id: "personal-style", label: "Develop a personal style" },
      { id: "portfolio", label: "Build a portfolio" },
      { id: "finish-pieces", label: "Finish pieces I'm proud of" },
    ],
  },
  {
    id: "fashion-styling",
    label: "Fashion & Styling",
    hint: "Wardrobe, color & outfits",
    icon: Shirt,
    subcategories: [
      { id: "personal-styling", label: "Personal Styling" },
      { id: "wardrobe-building", label: "Wardrobe Building" },
      { id: "outfit-styling", label: "Outfit Styling" },
      { id: "color-coordination", label: "Color Coordination" },
      { id: "fashion-design", label: "Fashion Design" },
      { id: "styling-events", label: "Styling for Events" },
      other(),
    ],
    goals: [
      { id: "everyday-style", label: "Build everyday style confidence" },
      { id: "wardrobe", label: "Build a better wardrobe" },
      { id: "events", label: "Style for events" },
      { id: "color", label: "Understand color & fits" },
      { id: "personal-brand", label: "Develop a personal look" },
    ],
  },
  {
    id: "communication-speaking",
    label: "Communication & Public Speaking",
    hint: "Speak clearly & confidently",
    icon: MessageCircle,
    subcategories: [
      { id: "public-speaking", label: "Public Speaking" },
      { id: "presentation-skills", label: "Presentation Skills" },
      { id: "storytelling", label: "Storytelling" },
      { id: "conversation-skills", label: "Conversation Skills" },
      { id: "negotiation", label: "Negotiation" },
      { id: "workplace-communication", label: "Workplace Communication" },
      { id: "confidence-delivery", label: "Confidence / Delivery" },
      other(),
    ],
    goals: [
      { id: "speak-confidently", label: "Speak more confidently" },
      { id: "presentations", label: "Deliver better presentations" },
      { id: "storytelling", label: "Tell clearer stories" },
      { id: "workplace", label: "Communicate better at work" },
      { id: "reduce-nerves", label: "Feel calmer when speaking" },
    ],
  },
  {
    id: "languages",
    label: "Languages",
    hint: "Conversation & pronunciation",
    icon: Languages,
    subcategories: [
      { id: "spoken-english", label: "Spoken English" },
      { id: "hindi", label: "Hindi" },
      { id: "regional-languages", label: "Regional Languages" },
      { id: "foreign-languages", label: "Foreign Languages" },
      { id: "pronunciation", label: "Pronunciation" },
      { id: "conversation-practice", label: "Conversation Practice" },
      other(),
    ],
    goals: [
      { id: "conversation", label: "Hold everyday conversations" },
      { id: "pronunciation", label: "Improve pronunciation" },
      { id: "fluency", label: "Build fluency & confidence" },
      { id: "travel", label: "Prepare for travel or work" },
      { id: "from-scratch", label: "Start from scratch" },
    ],
  },
  {
    id: "sports",
    label: "Sports",
    hint: "Skills, drills & match play",
    icon: Trophy,
    subcategories: [
      { id: "badminton", label: "Badminton" },
      { id: "tennis", label: "Tennis" },
      { id: "cricket", label: "Cricket" },
      { id: "football", label: "Football" },
      { id: "swimming", label: "Swimming" },
      { id: "table-tennis", label: "Table Tennis" },
      { id: "basketball", label: "Basketball" },
      other(),
    ],
    goals: [
      { id: "from-scratch", label: "Learn from scratch" },
      { id: "technique", label: "Improve technique" },
      { id: "fitness-sport", label: "Get fitter through the sport" },
      { id: "competition", label: "Prepare for matches" },
      { id: "fun", label: "Play more confidently for fun" },
    ],
  },
  {
    id: "diy-crafts",
    label: "DIY & Crafts",
    hint: "Handmade skills & home projects",
    icon: Hammer,
    subcategories: [
      { id: "woodworking", label: "Woodworking" },
      { id: "sewing", label: "Sewing" },
      { id: "crochet", label: "Crochet" },
      { id: "knitting", label: "Knitting" },
      { id: "crafts", label: "Crafts" },
      { id: "handmade-products", label: "Handmade Products" },
      { id: "home-diy", label: "Home DIY" },
      other(),
    ],
    goals: [
      { id: "from-scratch", label: "Learn from scratch" },
      { id: "finish-projects", label: "Finish projects I start" },
      { id: "gifts", label: "Make gifts & handmade items" },
      { id: "home-projects", label: "Handle home DIY projects" },
      { id: "improve-technique", label: "Improve technique" },
    ],
  },
  {
    id: "gardening-plants",
    label: "Gardening & Plants",
    hint: "Indoor greens to home gardens",
    icon: Flower2,
    subcategories: [
      { id: "indoor-plants", label: "Indoor Plants" },
      { id: "balcony-gardening", label: "Balcony Gardening" },
      { id: "home-gardening", label: "Home Gardening" },
      { id: "vegetable-gardening", label: "Vegetable Gardening" },
      { id: "plant-care", label: "Plant Care" },
      { id: "composting", label: "Composting" },
      other(),
    ],
    goals: [
      { id: "keep-plants-alive", label: "Keep plants healthy" },
      { id: "balcony", label: "Start a balcony garden" },
      { id: "grow-food", label: "Grow vegetables at home" },
      { id: "plant-care", label: "Understand plant care basics" },
      { id: "from-scratch", label: "Learn from scratch" },
    ],
  },
  {
    id: "performance-creative",
    label: "Performance & Creative Skills",
    hint: "Acting, voice & stage",
    icon: Drama,
    subcategories: [
      { id: "acting", label: "Acting" },
      { id: "theatre", label: "Theatre" },
      { id: "voice", label: "Voice" },
      { id: "stage-performance", label: "Stage Performance" },
      other(),
    ],
    goals: [
      { id: "from-scratch", label: "Learn from scratch" },
      { id: "audition", label: "Prepare for an audition" },
      { id: "stage-presence", label: "Build stage presence" },
      { id: "voice", label: "Strengthen voice & delivery" },
      { id: "performance", label: "Prepare for a performance" },
    ],
  },
];

export const NON_ACADEMIC_CATEGORY_IDS = NON_ACADEMIC_CATEGORIES.map((c) => c.id);

export function getNonAcademicCategory(
  id: string | null | undefined
): NonAcademicCategory | undefined {
  if (!id) return undefined;
  return NON_ACADEMIC_CATEGORIES.find((c) => c.id === id);
}

export function getNonAcademicSubcategoryLabel(
  categoryId: string | null | undefined,
  subcategoryId: string | null | undefined
): string | null {
  if (!categoryId || !subcategoryId) return null;
  const cat = getNonAcademicCategory(categoryId);
  return cat?.subcategories.find((s) => s.id === subcategoryId)?.label ?? null;
}

export function getNonAcademicGoalsForCategory(
  categoryId: string | null | undefined
): NonAcademicGoal[] {
  return getNonAcademicCategory(categoryId)?.goals ?? [];
}

export function isOtherSubcategory(subcategoryId: string | null | undefined): boolean {
  return subcategoryId === "other";
}
