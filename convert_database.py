#!/usr/bin/env python3
import sqlite3
import os

# Read from original database
source_db = 'db/spam_terms.db'
target_db = 'db/spam_terms_converted.db'

# Connect to source database
conn_source = sqlite3.connect(source_db)
cursor_source = conn_source.cursor()

# Get all data from categorizer_probability
cursor_source.execute("SELECT word, probHam, probSpam, tfHam, tfSpam, idfHam, idfSpam FROM categorizer_probability")
rows = cursor_source.fetchall()

print(f"Found {len(rows)} records in categorizer_probability")

# Create new database with spam_terms structure
if os.path.exists(target_db):
    os.remove(target_db)

conn_target = sqlite3.connect(target_db)
cursor_target = conn_target.cursor()

# Create spam_terms table
cursor_target.execute('''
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
cursor_target.execute('CREATE INDEX index_spam_terms_score ON spam_terms(score)')
cursor_target.execute('CREATE INDEX index_spam_terms_isActive ON spam_terms(isActive)')
cursor_target.execute('CREATE INDEX index_spam_terms_term ON spam_terms(term)')

# Convert data
converted_count = 0
for row in rows:
    word, probHam, probSpam, tfHam, tfSpam, idfHam, idfSpam = row
    
    # Skip if any probability is None
    if probHam is None or probSpam is None:
        continue
    
    # Calculate counts (approximate from tf values)
    countSpam = int(tfSpam * 1000) if tfSpam else 0
    countHam = int(tfHam * 1000) if tfHam else 0
    
    # Calculate score (log ratio)
    if probHam > 0 and probSpam > 0:
        score = abs(probSpam / probHam) if probHam > 0 else 0
    else:
        score = 1.0
    
    # Determine if active (spam probability > 0.1)
    isActive = 1 if probSpam > 0.1 else 0
    
    try:
        cursor_target.execute('''
        INSERT INTO spam_terms (term, probSpam, probHam, countSpam, countHam, score, isActive)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        ''', (word, probSpam, probHam, countSpam, countHam, score, isActive))
        converted_count += 1
    except sqlite3.IntegrityError:
        # Skip duplicates
        continue

conn_target.commit()

# Verify
cursor_target.execute("SELECT COUNT(*) FROM spam_terms")
count = cursor_target.fetchone()[0]

print(f"Converted {converted_count} records")
print(f"Final database has {count} spam terms")

# Show sample data
cursor_target.execute("SELECT term, score, isActive FROM spam_terms ORDER BY score LIMIT 10")
sample = cursor_target.fetchall()
print("\nTop 10 spam terms (lowest scores):")
for row in sample:
    print(f"  {row[0]}: score={row[1]:.3f}, active={row[2]}")

conn_source.close()
conn_target.close()

print(f"\nConverted database created at {target_db}")
print(f"File size: {os.path.getsize(target_db)} bytes")
