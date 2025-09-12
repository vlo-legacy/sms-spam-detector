#!/usr/bin/env python3
import sqlite3
import json
import os

# Read JSON data
json_file = 'app/src/main/assets/databases/spam_terms.json'
with open(json_file, 'r', encoding='utf-8') as f:
    spam_terms = json.load(f)

# Create database directory
os.makedirs('db', exist_ok=True)

# Create SQLite database
db_path = 'db/spam_terms.db'
if os.path.exists(db_path):
    os.remove(db_path)

conn = sqlite3.connect(db_path)
cursor = conn.cursor()

# Create table with exact schema that Room expects
cursor.execute('''
CREATE TABLE spam_terms (
    term TEXT PRIMARY KEY NOT NULL,
    probSpam REAL NOT NULL,
    probHam REAL NOT NULL,
    countSpam INTEGER NOT NULL,
    countHam INTEGER NOT NULL,
    score REAL NOT NULL,
    isActive INTEGER NOT NULL
)
''')

# Create indices
cursor.execute('CREATE INDEX index_spam_terms_score ON spam_terms(score)')
cursor.execute('CREATE INDEX index_spam_terms_isActive ON spam_terms(isActive)')
cursor.execute('CREATE INDEX index_spam_terms_term ON spam_terms(term)')

# Insert data from JSON
for term_data in spam_terms:
    cursor.execute('''
    INSERT INTO spam_terms (term, probSpam, probHam, countSpam, countHam, score, isActive)
    VALUES (?, ?, ?, ?, ?, ?, ?)
    ''', (
        term_data['term'],
        term_data['probSpam'],
        term_data['probHam'],
        term_data['countSpam'],
        term_data['countHam'],
        term_data['score'],
        1 if term_data['isActive'] else 0
    ))

# Verify data
cursor.execute("SELECT COUNT(*) FROM spam_terms")
count = cursor.fetchone()[0]
print(f"Inserted {count} spam terms")

# Verify schema
cursor.execute("PRAGMA table_info(spam_terms)")
schema = cursor.fetchall()
print("\nDatabase schema:")
for col in schema:
    print(f"  {col[1]}: {col[2]} {'NOT NULL' if col[3] else 'NULL'} {'PRIMARY KEY' if col[5] else ''}")

# Show sample data
cursor.execute("SELECT term, score, isActive FROM spam_terms LIMIT 5")
sample = cursor.fetchall()
print("\nSample data:")
for row in sample:
    print(f"  {row[0]}: score={row[1]}, active={row[2]}")

conn.commit()
conn.close()

print(f"\nDatabase created successfully at {db_path}")
print(f"File size: {os.path.getsize(db_path)} bytes")
