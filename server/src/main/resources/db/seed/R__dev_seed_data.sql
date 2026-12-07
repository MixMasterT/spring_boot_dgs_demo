-- Dev-only demo data. Loaded only when the `dev` Spring profile is active
-- (see application-dev.properties).
--
-- This is a *repeatable* migration (R__): Flyway re-runs it whenever this file's
-- contents change, after all versioned migrations. So it must be idempotent:
-- it wipes the demo tables and re-inserts everything.
-- Ratings and genres are approximate and for demo purposes only.

truncate table profile_hidden_show, profile, show, account restart identity cascade;

-- ---------------------------------------------------------------- shows (26)
insert into show (title, release_year, genre, rating, description) values
    -- TV_Y
    ('Bluey',                                2018, 'Kids & Family',    'TV_Y',  'A playful puppy turns everyday family life into imaginative games.'),
    ('Peppa Pig',                            2004, 'Kids & Family',    'TV_Y',  'A cheerful little pig and her family enjoy small adventures and muddy puddles.'),
    ('Octonauts',                            2010, 'Animation',        'TV_Y',  'An undersea crew of animal explorers rescues creatures and studies ocean life.'),
    ('Puffin Rock',                          2015, 'Animation',        'TV_Y',  'A young puffin and her brother explore their island home off the Irish coast.'),
    -- TV_Y7
    ('Avatar: The Last Airbender',           2005, 'Animation',        'TV_Y7', 'A young monk who can control all four elements tries to end a long war.'),
    ('Pokémon',                              1997, 'Animation',        'TV_Y7', 'A determined trainer travels the world catching and befriending creatures.'),
    ('SpongeBob SquarePants',                1999, 'Animation',        'TV_Y7', 'An upbeat sea sponge works at a burger joint and gets into undersea mischief.'),
    ('Kung Fu Panda: The Paws of Destiny',   2018, 'Animation',        'TV_Y7', 'Four young pandas discover mystical powers and train to protect them.'),
    -- TV_G
    ('Full House',                           1987, 'Comedy',           'TV_G',  'A widowed dad raises three daughters with help from two unlikely roommates.'),
    ('Fuller House',                         2016, 'Comedy',           'TV_G',  'The next generation of a familiar family shares one very crowded house.'),
    ('Planet Earth',                         2006, 'Documentary',      'TV_G',  'A landmark survey of the planet''s habitats, filmed in high definition.'),
    -- TV_PG
    ('The Great British Baking Show',        2010, 'Reality',          'TV_PG', 'Amateur bakers compete in a tent of gentle pressure and impressive cakes.'),
    ('Our Planet',                           2019, 'Documentary',      'TV_PG', 'Wildlife and wild places, and what climate change means for them.'),
    ('Gilmore Girls',                        2000, 'Drama',            'TV_PG', 'A fast-talking mother and daughter navigate life in a quirky small town.'),
    ('Nailed It!',                           2018, 'Reality',          'TV_PG', 'Home bakers with more enthusiasm than skill attempt showpiece desserts.'),
    -- TV_14
    ('Stranger Things',                      2016, 'Sci-Fi & Fantasy', 'TV_14', 'Kids in a small town face secret experiments and a terrifying parallel world.'),
    ('Wednesday',                            2022, 'Sci-Fi & Fantasy', 'TV_14', 'A deadpan teen sleuth investigates a mystery at a school for outcasts.'),
    ('The Office',                           2005, 'Comedy',           'TV_14', 'A mockumentary about the daily absurdities of a paper company branch office.'),
    ('Cobra Kai',                            2018, 'Drama',            'TV_14', 'Decades after their famous match, two rivals reopen old karate wounds.'),
    ('Arcane',                               2021, 'Animation',        'TV_14', 'Two sisters end up on opposite sides of a conflict between rich and poor cities.'),
    -- TV_MA
    ('Ozark',                                2017, 'Crime & Thriller', 'TV_MA', 'A financial planner relocates his family and launders money for a cartel.'),
    ('The Crown',                            2016, 'Drama',            'TV_MA', 'A dramatized chronicle of the reign of Queen Elizabeth II.'),
    ('Squid Game',                           2021, 'Crime & Thriller', 'TV_MA', 'Desperate contestants play deadly children''s games for a huge cash prize.'),
    ('Dead to Me',                           2019, 'Comedy',           'TV_MA', 'Two grieving women form an unlikely friendship built on a shocking secret.'),
    ('Orange Is the New Black',              2013, 'Drama',            'TV_MA', 'A woman serving time in a federal prison adapts to life on the inside.'),
    ('Black Mirror',                         2011, 'Sci-Fi & Fantasy', 'TV_MA', 'Standalone stories about technology and its unsettling side effects.');

-- ---------------------------------------------------------------- households
-- Demo logins (dev only; documented in the README):
--   rivera@example.com / rivera-demo     PINs: Maria 1111, Daniel 2222
--   chen@example.com   / chen-demo       PIN:  Wei 3333
-- Hashes are BCrypt. The {bcrypt} prefix tells Spring Security's
-- DelegatingPasswordEncoder which algorithm produced the hash, so the algorithm
-- can be changed later without breaking existing passwords.
insert into account (name, email, password_hash) values
    ('Rivera Household', 'rivera@example.com',   -- 2 adults, 3 children
     '{bcrypt}$2b$10$K/wJ11oRR3/o2vFpByVK6./4PtWtFZArYxkjCXM4PYwyCWrcHAyv2'),
    ('Chen Household',   'chen@example.com',     -- 1 adult, 1 child (used to test cross-household access)
     '{bcrypt}$2b$10$sdefyXTKCUpqHzRzIANUz.EFHI98u6N0PcbE63fEGUvZLGLRtFVFm');

-- Rows from a SELECT/JOIN come back in no guaranteed order, so the ids the
-- database hands out would be unpredictable too. sort_order + ORDER BY makes
-- the insert order (and therefore the ids) deterministic.
insert into profile (account_id, display_name, profile_type, max_rating, avatar_key, pin_hash)
select a.id, p.display_name, p.profile_type, p.max_rating, p.avatar_key, p.pin_hash
from (values
    (1, 'Rivera Household', 'Maria',  'ADULT', null,    'red-fox',      '{bcrypt}$2b$10$pojFtZsJTIciPRjsceqscufSSHPNu1C7pInlTkszTPZRio8bpBO4S'),
    (2, 'Rivera Household', 'Daniel', 'ADULT', null,    'green-owl',    '{bcrypt}$2b$10$1OongXRKbiJHFZom4eDKm.F.NRrL0pB.yC1pHi3aTYQQTAD2QxCqq'),
    (3, 'Rivera Household', 'Sofia',  'CHILD', 'TV_PG', 'purple-cat',   null),
    (4, 'Rivera Household', 'Leo',    'CHILD', 'TV_Y7', 'orange-tiger', null),
    (5, 'Rivera Household', 'Mia',    'CHILD', 'TV_Y',  'pink-bunny',   null),
    (6, 'Chen Household',   'Wei',    'ADULT', null,    'blue-whale',   '{bcrypt}$2b$10$pkfFBDbfavw2s5QuU3YnVOwqwkPspwb7qESwK6J/xaBReN1pY189K'),
    (7, 'Chen Household',   'Lily',   'CHILD', 'TV_14', 'yellow-bee',   null)
) as p(sort_order, account_name, display_name, profile_type, max_rating, avatar_key, pin_hash)
join account a on a.name = p.account_name
order by p.sort_order;

-- ---------------------------------------------------------------- hidden shows
insert into profile_hidden_show (profile_id, show_id)
select pr.id, s.id
from (values
    ('Sofia', 'Nailed It!'),
    ('Leo',   'Pokémon')
) as h(display_name, title)
join profile pr on pr.display_name = h.display_name
join show s     on s.title = h.title;
