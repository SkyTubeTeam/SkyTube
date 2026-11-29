/*
 * SkyTube
 * Copyright (C) 2018  Ramon Mifsud
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation (version 3 of the License).
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package free.rm.skytube.businessobjects.YouTube.POJOs;

import java.io.Serializable;

/**
 * A POJO class to store a YouTube Playlist.
 */
public class YouTubePlaylist extends CardData implements Serializable {

	private long                 videoCount = 0;

	/** The YouTube Channel object that this playlist belongs to. */
	private YouTubeChannel channel;

	public YouTubePlaylist(String id, String title, String description, Long publishDate, long videoCount, String thumbnailUrl, YouTubeChannel channel) {
		this.id = id;
		this.title = title;
		this.description = description;
		this.publishTimestamp = publishDate;
		this.videoCount = videoCount;
		this.thumbnailUrl = thumbnailUrl;
		this.channel = channel;
	}

	public long getVideoCount() {
		return videoCount;
	}

	public String getBannerUrl() {
		return channel != null ? channel.getBannerUrl() : null;
	}

	public String getChannelTitle() {
		return channel != null ? channel.getTitle() : null;
	}

}
