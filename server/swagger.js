const swaggerSpec = {
  openapi: '3.0.3',
  info: {
    title: 'Relaxify Music API',
    version: '1.3.8',
    description: 'Complete REST API documentation for Relaxify Music (Auth, Search, Streaming, Lyrics, Playlists, Recommendations, Liked Songs, and System).',
  },
  servers: [
    { url: '/', description: 'Current host (auto)' },
    { url: 'http://localhost:5000', description: 'Local development server' },
    { url: 'https://music-dy9t.onrender.com', description: 'Production Render server' },
  ],
  components: {
    securitySchemes: {
      bearerAuth: {
        type: 'http',
        scheme: 'bearer',
        bearerFormat: 'JWT',
        description: 'Paste the JWT token returned by /api/auth/login or /api/auth/signup',
      },
    },
    schemas: {
      Track: {
        type: 'object',
        properties: {
          videoId: { type: 'string', example: 'dQw4w9WgXcQ' },
          title: { type: 'string', example: 'Song Title' },
          channel: { type: 'string', example: 'Artist Name' },
          thumbnail: { type: 'string', example: 'https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg' },
          duration: { type: 'number', example: 215 },
        },
      },
      ErrorResponse: {
        type: 'object',
        properties: {
          error: { type: 'string' },
        },
      },
    },
  },
  tags: [
    { name: 'Auth', description: 'User authentication & account management' },
    { name: 'Search', description: 'YouTube music search, suggestions & search history' },
    { name: 'Stream & Playback', description: 'Audio streaming, downloads, related radio, durations & lyrics' },
    { name: 'Playlists & Recommendations', description: 'Curated home playlists & personalized recommendations' },
    { name: 'Liked Songs', description: 'User liked songs' },
    { name: 'User Playlists', description: 'Custom user playlists' },
    { name: 'System', description: 'Health check & APK app version' },
  ],
  paths: {
    '/health': {
      get: {
        tags: ['System'],
        summary: 'Health check',
        responses: {
          200: { description: 'Server is healthy' },
        },
      },
    },
    '/api/app-version': {
      get: {
        tags: ['System'],
        summary: 'Get latest Android APK version metadata',
        responses: {
          200: { description: 'Version info JSON' },
        },
      },
    },
    '/api/auth/signup': {
      post: {
        tags: ['Auth'],
        summary: 'Register a new user',
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: {
                type: 'object',
                required: ['name', 'email', 'password'],
                properties: {
                  name: { type: 'string', example: 'Nitin' },
                  email: { type: 'string', format: 'email', example: 'nitin@example.com' },
                  password: { type: 'string', example: 'secret123' },
                },
              },
            },
          },
        },
        responses: {
          201: { description: 'Account created, returns token and user' },
          400: { description: 'Validation error' },
        },
      },
    },
    '/api/auth/login': {
      post: {
        tags: ['Auth'],
        summary: 'Login with email and password',
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: {
                type: 'object',
                required: ['email', 'password'],
                properties: {
                  email: { type: 'string', format: 'email', example: 'nitin@example.com' },
                  password: { type: 'string', example: 'secret123' },
                },
              },
            },
          },
        },
        responses: {
          200: { description: 'Login successful, returns JWT token and user' },
          401: { description: 'Invalid credentials' },
        },
      },
    },
    '/api/auth/me': {
      get: {
        tags: ['Auth'],
        summary: 'Get current authenticated user',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'Current user object' },
          401: { description: 'Unauthorized' },
        },
      },
    },
    '/api/auth/users': {
      get: {
        tags: ['Auth'],
        summary: 'Get total account count and list of registered users',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'Returns { totalUsers, users }' },
          401: { description: 'Unauthorized' },
        },
      },
    },
    '/api/auth/update': {
      put: {
        tags: ['Auth'],
        summary: 'Update user name or password',
        security: [{ bearerAuth: [] }],
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: {
                type: 'object',
                properties: {
                  name: { type: 'string' },
                  password: { type: 'string' },
                },
              },
            },
          },
        },
        responses: {
          200: { description: 'Account updated' },
          401: { description: 'Unauthorized' },
        },
      },
    },
    '/api/auth/reset-password': {
      put: {
        tags: ['Auth'],
        summary: 'Reset a user password (and optional name) by email',
        security: [{ bearerAuth: [] }],
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: {
                type: 'object',
                required: ['email', 'newPassword'],
                properties: {
                  email: { type: 'string', format: 'email', example: 'user@example.com' },
                  newPassword: { type: 'string', example: 'newpass123' },
                  name: { type: 'string', description: 'Optional updated display name' },
                },
              },
            },
          },
        },
        responses: {
          200: { description: 'Password updated successfully' },
          400: { description: 'Validation error' },
          401: { description: 'Unauthorized' },
          404: { description: 'User not found' },
        },
      },
    },
    '/api/auth/delete': {
      delete: {
        tags: ['Auth'],
        summary: 'Delete user account',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'Account deleted' },
          401: { description: 'Unauthorized' },
        },
      },
    },
    '/api/search': {
      get: {
        tags: ['Search'],
        summary: 'Search music tracks',
        parameters: [
          { name: 'q', in: 'query', required: true, schema: { type: 'string' }, example: 'arijit singh' },
          { name: 'fresh', in: 'query', required: false, schema: { type: 'string', enum: ['0', '1'] }, description: 'Set to 1 to bypass cache' },
        ],
        responses: {
          200: { description: 'List of matching tracks' },
          400: { description: 'Missing query parameter' },
        },
      },
    },
    '/api/search-suggestions': {
      get: {
        tags: ['Search'],
        summary: 'Get instant autocomplete & user history search suggestions',
        security: [{ bearerAuth: [] }],
        parameters: [
          { name: 'q', in: 'query', required: true, schema: { type: 'string' }, example: 'arij' },
        ],
        responses: {
          200: { description: 'Array of suggestion strings' },
          401: { description: 'Unauthorized' },
        },
      },
    },
    '/api/search-history': {
      get: {
        tags: ['Search'],
        summary: 'Get recent search history for user',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'Array of recent search queries' },
        },
      },
      post: {
        tags: ['Search'],
        summary: 'Save a search query to user history',
        security: [{ bearerAuth: [] }],
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: {
                type: 'object',
                required: ['query'],
                properties: {
                  query: { type: 'string', example: 'kesariya' },
                },
              },
            },
          },
        },
        responses: {
          200: { description: 'Saved successfully' },
        },
      },
      delete: {
        tags: ['Search'],
        summary: 'Clear all search history for user',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'Cleared successfully' },
        },
      },
    },
    '/api/search-history/{query}': {
      delete: {
        tags: ['Search'],
        summary: 'Delete a specific query from user search history',
        security: [{ bearerAuth: [] }],
        parameters: [
          { name: 'query', in: 'path', required: true, schema: { type: 'string' } },
        ],
        responses: {
          200: { description: 'Deleted successfully' },
        },
      },
    },
    '/api/stream': {
      get: {
        tags: ['Stream & Playback'],
        summary: 'Stream audio for a YouTube video URL',
        parameters: [
          { name: 'url', in: 'query', required: true, schema: { type: 'string' }, example: 'https://www.youtube.com/watch?v=dQw4w9WgXcQ' },
        ],
        responses: {
          200: { description: 'Audio stream' },
        },
      },
    },
    '/api/stream/download': {
      get: {
        tags: ['Stream & Playback'],
        summary: 'Download audio file for a YouTube video',
        parameters: [
          { name: 'url', in: 'query', required: true, schema: { type: 'string' } },
          { name: 'title', in: 'query', required: false, schema: { type: 'string' } },
        ],
        responses: {
          200: { description: 'Downloadable audio attachment' },
        },
      },
    },
    '/api/related': {
      get: {
        tags: ['Stream & Playback'],
        summary: 'Get YouTube Music-style related Up Next tracks',
        parameters: [
          { name: 'videoId', in: 'query', required: true, schema: { type: 'string' }, example: 'dQw4w9WgXcQ' },
          { name: 'title', in: 'query', required: false, schema: { type: 'string' } },
          { name: 'channel', in: 'query', required: false, schema: { type: 'string' } },
        ],
        responses: {
          200: { description: 'Related tracks array' },
        },
      },
    },
    '/api/durations': {
      get: {
        tags: ['Stream & Playback'],
        summary: 'Batch fetch durations for comma-separated videoIds',
        parameters: [
          { name: 'ids', in: 'query', required: true, schema: { type: 'string' }, example: 'dQw4w9WgXcQ,kJQP7kiw5Fk' },
        ],
        responses: {
          200: { description: 'Map of videoId to duration seconds' },
        },
      },
    },
    '/api/lyrics': {
      get: {
        tags: ['Stream & Playback'],
        summary: 'Fetch synced or plain lyrics for a track',
        parameters: [
          { name: 'title', in: 'query', required: true, schema: { type: 'string' }, example: 'Tum Hi Ho' },
          { name: 'channel', in: 'query', required: false, schema: { type: 'string' } },
          { name: 'videoId', in: 'query', required: false, schema: { type: 'string' } },
        ],
        responses: {
          200: { description: 'Synced and plain lyrics' },
        },
      },
    },
    '/api/playlists/all': {
      get: {
        tags: ['Playlists & Recommendations'],
        summary: 'Get all curated home playlists',
        parameters: [
          { name: 'fresh', in: 'query', required: false, schema: { type: 'string', enum: ['0', '1'] } },
        ],
        responses: {
          200: { description: 'Curated playlists map' },
        },
      },
    },
    '/api/playlists/{type}': {
      get: {
        tags: ['Playlists & Recommendations'],
        summary: 'Get a specific curated playlist by type',
        parameters: [
          { name: 'type', in: 'path', required: true, schema: { type: 'string' }, example: 'trending' },
          { name: 'fresh', in: 'query', required: false, schema: { type: 'string', enum: ['0', '1'] } },
        ],
        responses: {
          200: { description: 'Playlist tracks' },
        },
      },
    },
    '/api/recommendations': {
      post: {
        tags: ['Playlists & Recommendations'],
        summary: 'Get personalized recommendations from recent searches & played tracks',
        requestBody: {
          required: false,
          content: {
            'application/json': {
              schema: {
                type: 'object',
                properties: {
                  recentSearches: { type: 'array', items: { type: 'string' } },
                  recentlyPlayed: { type: 'array', items: { $ref: '#/components/schemas/Track' } },
                  fresh: { type: 'boolean' },
                },
              },
            },
          },
        },
        responses: {
          200: { description: 'Recommended tracks' },
        },
      },
    },
    '/api/liked': {
      get: {
        tags: ['Liked Songs'],
        summary: 'Get liked video IDs for user',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'Liked video IDs' },
        },
      },
    },
    '/api/liked/songs': {
      get: {
        tags: ['Liked Songs'],
        summary: 'Get full liked song objects for user',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'Liked songs list' },
        },
      },
    },
    '/api/liked/toggle': {
      post: {
        tags: ['Liked Songs'],
        summary: 'Toggle like status for a track',
        security: [{ bearerAuth: [] }],
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: { $ref: '#/components/schemas/Track' },
            },
          },
        },
        responses: {
          200: { description: 'Updated liked state' },
        },
      },
    },
    '/api/user-playlists': {
      get: {
        tags: ['User Playlists'],
        summary: 'Get all custom playlists created by user',
        security: [{ bearerAuth: [] }],
        responses: {
          200: { description: 'User playlists array' },
        },
      },
      post: {
        tags: ['User Playlists'],
        summary: 'Create a new custom playlist',
        security: [{ bearerAuth: [] }],
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: {
                type: 'object',
                required: ['name'],
                properties: {
                  name: { type: 'string', example: 'Late Night Vibes' },
                },
              },
            },
          },
        },
        responses: {
          201: { description: 'Created playlist' },
        },
      },
    },
    '/api/user-playlists/{id}': {
      delete: {
        tags: ['User Playlists'],
        summary: 'Delete a user playlist',
        security: [{ bearerAuth: [] }],
        parameters: [
          { name: 'id', in: 'path', required: true, schema: { type: 'integer' } },
        ],
        responses: {
          200: { description: 'Playlist deleted' },
        },
      },
    },
    '/api/user-playlists/{id}/songs': {
      get: {
        tags: ['User Playlists'],
        summary: 'Get songs in a user playlist',
        security: [{ bearerAuth: [] }],
        parameters: [
          { name: 'id', in: 'path', required: true, schema: { type: 'integer' } },
        ],
        responses: {
          200: { description: 'Playlist songs' },
        },
      },
      post: {
        tags: ['User Playlists'],
        summary: 'Add a song to a user playlist',
        security: [{ bearerAuth: [] }],
        parameters: [
          { name: 'id', in: 'path', required: true, schema: { type: 'integer' } },
        ],
        requestBody: {
          required: true,
          content: {
            'application/json': {
              schema: { $ref: '#/components/schemas/Track' },
            },
          },
        },
        responses: {
          200: { description: 'Song added' },
        },
      },
    },
    '/api/user-playlists/{id}/songs/{videoId}': {
      delete: {
        tags: ['User Playlists'],
        summary: 'Remove a song from a user playlist',
        security: [{ bearerAuth: [] }],
        parameters: [
          { name: 'id', in: 'path', required: true, schema: { type: 'integer' } },
          { name: 'videoId', in: 'path', required: true, schema: { type: 'string' } },
        ],
        responses: {
          200: { description: 'Song removed' },
        },
      },
    },
  },
};

module.exports = swaggerSpec;
